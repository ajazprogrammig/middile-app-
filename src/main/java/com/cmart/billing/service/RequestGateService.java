package com.cmart.billing.service;

import com.fasterxml.jackson.databind.json.JsonMapper;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

import static com.cmart.billing.util.Common.*;

@Service
public class RequestGateService {

    public static final String SESSION_TOKEN_ATTR = "SESSION_TOKEN";
    public static final String SESSION_USER_ID_ATTR = "UserId";
    public static final String SESSION_USER_KEY_ATTR = "LOGGED_IN_USER";
    public static final String REQ_RESOLVED_USER_ID_ATTR = "ResolvedUserId";

    @PersistenceContext
    private EntityManager em;

    private final JsonMapper jsonMapper = new JsonMapper();

    public record GateDecision(
            boolean handled,
            String viewOrRedirect,
            int statusCode,
            Object responseBody
    ) {
        public static GateDecision proceedTrueActivity() {
            return new GateDecision(false, null, 200, null);
        }

        public static GateDecision redirect(String target) {
            return new GateDecision(true, "redirect:" + target, 302, null);
        }

        public static GateDecision json(int statusCode, Object body) {
            return new GateDecision(true, null, statusCode, body);
        }
    }

    @Transactional
    public GateDecision enforceIncoming(HttpServletRequest request,
                                        HttpServletResponse response,
                                        HttpSession session,
                                        String method,
                                        String uri,
                                        String rawBody,
                                        String createdByHeader) {
        String actor = resolveActor(request, session, createdByHeader);
        printLog("actor");
        printLog(actor);
        saveRequestLog(uri, method, rawBody, actor, "INCOMING");

        boolean isLoginEndpoint = isLoginUri(uri);

        if (isLoginEndpoint && ("POST".equalsIgnoreCase(method) || "PUT".equalsIgnoreCase(method))) {
            printLog("Yes Login!!");
            Map<String, Object> parsed = parseJsonObject(rawBody);
            printLog("parsed");
            printLog(parsed + "");
            if (parsed == null || !hasExactKeys(parsed, Set.of("emailId", "password", "deviceInfo"))) {
                saveRequestLog(uri, method, rawBody, actor, "REJECTED_EXTRA_OR_MISSING_LOGIN_KEYS");
                return GateDecision.json(400, Map.of("error", "ONLY emailId, password and deviceInfo are allowed"));
            }
        }

        if (!isLoginEndpoint && hasBody(rawBody)) {
            Map<String, Object> parsed = parseJsonObject(rawBody);
            if (parsed == null) {
                return GateDecision.json(400, Map.of("error", "Invalid JSON request body"));
            }
            Set<String> allowedKeys = allowedRequestKeysForUri(uri);
            if (allowedKeys != null && !hasOnlyAllowedKeys(parsed, allowedKeys)) {
                return GateDecision.json(400, Map.of("error", "Unexpected extra key(s) in request JSON"));
            }
        }

        if (!isLoginEndpoint && requiresActiveSession(method, uri)) {
            String token = extractSessionToken(request, session);
            printLog("token");
            printLog(token);
            if (token == null || token.isBlank()) {
                return GateDecision.json(401, Map.of("authenticated", false, "error", "Session expired or invalid"));
            }

            Long resolvedUserId = getSessionUserId(session);
            if (resolvedUserId == null) {
                resolvedUserId = findActiveUserIdByToken(token.trim());
            } else if (!isActiveSessionTokenInDb(token.trim())) {
                resolvedUserId = null;
            }

            if (resolvedUserId == null) {
                return GateDecision.json(401, Map.of("authenticated", false, "error", "Session expired or invalid"));
            }

            attachSessionAndRequestContext(request, session, token.trim(), resolvedUserId, null);
        }

        return executeTrueActivity(request, response, session, method, uri, rawBody);
    }

    @Transactional
    public void saveRequestLog(String uri, String method, String payload, String createdBy, String direction) {
        String safeEndpoint = (uri == null || uri.isBlank()) ? "/" : uri;
        if (safeEndpoint.length() > 150) {
            safeEndpoint = safeEndpoint.substring(0, 150);
        }

        String safeCreatedBy = (createdBy == null || createdBy.isBlank()) ? "MobileApp" : createdBy.trim();
        if (safeCreatedBy.length() > 100) {
            safeCreatedBy = safeCreatedBy.substring(0, 100);
        }

        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("direction", direction);
        envelope.put("method", method);
        envelope.put("payload", payload == null ? "" : payload);

        try {
            jsonMapper.writeValueAsString(envelope);
        } catch (Exception ignored) {
        }
    }

    @Transactional
    public void recordAndValidateOutgoingResponse(HttpServletRequest request,
                                                  HttpServletResponse response,
                                                  HttpSession session,
                                                  String method,
                                                  String uri,
                                                  Object responseBody,
                                                  String createdByHeader) {
        String actor = resolveActor(request, session, createdByHeader);

        if (!isLoginUri(uri) && requiresActiveSession(method, uri)) {
            String token = extractSessionToken(request, session);
            if (token == null || token.isBlank() || findActiveUserIdByToken(token) == null) {
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            }
        }

        String serialized;
        try {
            serialized = responseBody == null ? "" : jsonMapper.writeValueAsString(responseBody);
        } catch (Exception e) {
            serialized = String.valueOf(responseBody);
        }

        saveRequestLog(uri, method, serialized, actor, "OUTGOING_RESPONSE");
    }

    @Transactional
    public GateDecision executeTrueActivity(HttpServletRequest request,
                                            HttpServletResponse response,
                                            HttpSession session,
                                            String method,
                                            String uri,
                                            String rawBody) {
        if (isLoginUri(uri) && ("POST".equalsIgnoreCase(method) || "PUT".equalsIgnoreCase(method))) {
            Map<String, Object> creds = parseJsonObject(rawBody);
            String usernameOrEmail = String.valueOf(creds.get("emailId")).trim();
            String plainPassword = String.valueOf(creds.get("password"));
            String passwordHash = sha256(plainPassword);

            @SuppressWarnings("unchecked")
            List<Object[]> rows = em.createNativeQuery(
                            "SELECT userid, username, email_id FROM user_name " +
                                    "WHERE (username = :u OR email_id = :u) " +
                                    "AND (password_hash = :ph OR password_hash = :plain) " +
                                    "AND is_active = 1 AND is_deleted = 0 LIMIT 1")
                    .setParameter("u", usernameOrEmail)
                    .setParameter("ph", passwordHash)
                    .setParameter("plain", plainPassword)
                    .getResultList();

            if (rows.isEmpty()) {
                return GateDecision.json(401, Map.of("authenticated", false, "message", "Invalid credentials"));
            }

            Object[] userRow = rows.get(0);
            Long userId = ((Number) userRow[0]).longValue();
            String dbUsername = String.valueOf(userRow[1]);
            String dbEmail = String.valueOf(userRow[2]);

            String sessionToken = UUID.randomUUID().toString().replace("-", "")
                    + UUID.randomUUID().toString().replace("-", "");
            if (sessionToken.length() > 128) {
                sessionToken = sessionToken.substring(0, 128);
            }

            String deviceInfo = Optional.ofNullable(request.getHeader("User-Agent")).orElse("MOBILE_APP");
            if (deviceInfo.length() > 255) {
                deviceInfo = deviceInfo.substring(0, 255);
            }

            String sessionDetailsJson = "{\"UserId\":" + userId + ",\"username\":\"" + escapeJson(dbUsername) + "\"}";

            em.createNativeQuery(
                            "INSERT INTO login (user_id, login_time, session_datails, session_token, is_active, device_info) " +
                                    "VALUES (:userId, NOW(3), CAST(:sessionDetails AS JSON), :sessionToken, 1, :deviceInfo)")
                    .setParameter("userId", userId)
                    .setParameter("sessionDetails", sessionDetailsJson)
                    .setParameter("sessionToken", sessionToken)
                    .setParameter("deviceInfo", deviceInfo)
                    .executeUpdate();

            attachSessionAndRequestContext(request, session, sessionToken, userId, dbEmail);
            addSessionTokenCookie(response, sessionToken);

            Map<String, Object> body = new LinkedHashMap<>();
            body.put("authenticated", true);
            body.put("success", true);
            body.put("userId", userId);
            body.put("username", dbUsername);
            body.put("sessionToken", sessionToken);
            return GateDecision.json(200, body);
        }

        return GateDecision.proceedTrueActivity();
    }

    private void attachSessionAndRequestContext(HttpServletRequest request,
                                                HttpSession session,
                                                String token,
                                                Long userId,
                                                String email) {
        if (request != null) {
            request.setAttribute(REQ_RESOLVED_USER_ID_ATTR, userId);
            request.setAttribute(SESSION_TOKEN_ATTR, token);
        }
        if (session != null) {
            if (!userId.equals(session.getAttribute(SESSION_USER_ID_ATTR))) {
                session.setAttribute(SESSION_USER_ID_ATTR, userId);
            }
            if (!token.equals(session.getAttribute(SESSION_TOKEN_ATTR))) {
                session.setAttribute(SESSION_TOKEN_ATTR, token);
            }
            if (email != null && !email.isBlank()) {
                session.setAttribute(SESSION_USER_KEY_ATTR, email);
            }
            session.setMaxInactiveInterval(resolveMaxInactiveInterval());
        }
    }

    private void addSessionTokenCookie(HttpServletResponse response, String sessionToken) {
        if (response == null || sessionToken == null || sessionToken.isBlank()) {
            return;
        }
        Cookie cookie = new Cookie(SESSION_TOKEN_ATTR, sessionToken);
        cookie.setPath("/");
        cookie.setHttpOnly(true);
        cookie.setMaxAge(resolveMaxInactiveInterval());
        response.addCookie(cookie);
    }

    private Long getSessionUserId(HttpSession session) {
        if (session == null || session.getAttribute(SESSION_USER_ID_ATTR) == null) {
            return null;
        }
        Object val = session.getAttribute(SESSION_USER_ID_ATTR);
        if (val instanceof Number n) {
            return n.longValue();
        }
        try {
            return Long.parseLong(val.toString().trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    public static Long resolveUserId(HttpServletRequest request, HttpSession session) {
        if (request != null && request.getAttribute(REQ_RESOLVED_USER_ID_ATTR) != null) {
            Object reqUid = request.getAttribute(REQ_RESOLVED_USER_ID_ATTR);
            if (reqUid instanceof Number n) {
                return n.longValue();
            }
            try {
                return Long.parseLong(reqUid.toString().trim());
            } catch (NumberFormatException ignored) {
            }
        }
        if (session != null && session.getAttribute(SESSION_USER_ID_ATTR) != null) {
            Object sesUid = session.getAttribute(SESSION_USER_ID_ATTR);
            if (sesUid instanceof Number n) {
                return n.longValue();
            }
            try {
                return Long.parseLong(sesUid.toString().trim());
            } catch (NumberFormatException ignored) {
            }
        }
        return null;
    }

    public boolean isActiveSessionTokenInDb(String sessionToken) {
        return findActiveUserIdByToken(sessionToken) != null;
    }

    public Long findActiveUserIdByToken(String sessionToken) {
        if (sessionToken == null || sessionToken.isBlank()) {
            return null;
        }
        @SuppressWarnings("unchecked")
        List<Object> rows = em.createNativeQuery(
                        "SELECT user_id FROM login WHERE session_token = :token AND is_active = 1 AND log_out_time IS NULL LIMIT 1")
                .setParameter("token", sessionToken.trim())
                .getResultList();
        if (rows.isEmpty() || rows.get(0) == null) {
            return null;
        }
        return ((Number) rows.get(0)).longValue();
    }

    private boolean isLoginUri(String uri) {
        if (uri == null) return false;
        return "/login/".equals(uri) || "/login".equals(uri) || "/api/auth/login".equals(uri);
    }

    private boolean requiresActiveSession(String method, String uri) {
        if ("GET".equalsIgnoreCase(method) && ("/".equals(uri) || uri.startsWith("/css/") || uri.startsWith("/js/") || uri.startsWith("/images/"))) {
            return false;
        }
        return !isLoginUri(uri);
    }

    private String extractSessionToken(HttpServletRequest request, HttpSession session) {
        if (request != null) {
            String headerToken = request.getHeader("X-Session-Token");
            if (headerToken != null && !headerToken.isBlank()) {
                return headerToken.trim();
            }
            Cookie[] cookies = request.getCookies();
            if (cookies != null) {
                for (Cookie c : cookies) {
                    if (SESSION_TOKEN_ATTR.equals(c.getName()) && c.getValue() != null && !c.getValue().isBlank()) {
                        return c.getValue().trim();
                    }
                }
            }
        }
        if (session != null) {
            Object attr = session.getAttribute(SESSION_TOKEN_ATTR);
            if (attr != null && !attr.toString().isBlank()) {
                return attr.toString().trim();
            }
        }
        return null;
    }

    private boolean hasBody(String rawBody) {
        return rawBody != null && !rawBody.isBlank();
    }

    private Map<String, Object> parseJsonObject(String rawBody) {
        if (rawBody == null || rawBody.isBlank()) return null;
        try {
            Object obj = jsonMapper.readValue(rawBody, Object.class);
            if (obj instanceof Map<?, ?> map) {
                Map<String, Object> out = new LinkedHashMap<>();
                for (Map.Entry<?, ?> e : map.entrySet()) {
                    if (e.getKey() != null) {
                        out.put(e.getKey().toString(), e.getValue());
                    }
                }
                return out;
            }
            return null;
        } catch (Exception e) {
            return null;
        }
    }

    private boolean hasExactKeys(Map<String, Object> map, Set<String> requiredKeys) {
        return map != null && map.keySet().equals(requiredKeys);
    }

    private boolean hasOnlyAllowedKeys(Map<String, Object> map, Set<String> allowedKeys) {
        return map != null && allowedKeys.containsAll(map.keySet());
    }

    private Set<String> allowedRequestKeysForUri(String uri) {
        if ("/api/categories".equals(uri)) {
            return Set.of("categoryName");
        }
        if ("/api/locations".equals(uri)) {
            return Set.of("country", "state", "district", "city", "pincode", "localArea");
        }
        if ("/api/suppliers".equals(uri)) {
            return Set.of("supplierCode", "supplierName", "contactPerson", "mobile", "email", "address", "city", "state", "pincode", "gstin");
        }
        if ("/api/users".equals(uri)) {
            return Set.of("username", "emailId", "password", "isActive");
        }
        if ("/api/inventory-products/batch".equals(uri)) {
            return Set.of("productName", "categoryName", "categoryCode", "brandName", "brandCode", "supplierName", "invoiceNo",
                    "purchaseDateTime", "manufacturingDateTime", "expiryDateTime", "stockQty", "numberOfProduct", "purchaseAmount",
                    "profitPercentage", "mrp", "discountPercentage", "saleAmount", "salePrice");
        }
        if ("/api/add-batch".equals(uri)) {
            return Set.of("batch_id", "total_sale_prouct");
        }
        return null;
    }

    private String resolveActor(HttpServletRequest request, HttpSession session, String headerActor) {
        if (headerActor != null && !headerActor.isBlank()) {
            return headerActor.trim();
        }
        Long uid = resolveUserId(request, session);
        if (uid != null) {
            return String.valueOf(uid);
        }
        if (session != null) {
            Object user = session.getAttribute(SESSION_USER_KEY_ATTR);
            if (user != null && !user.toString().isBlank()) {
                return user.toString().trim();
            }
        }
        return "MobileApp";
    }

    private String sha256(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            return input;
        }
    }

    private String escapeJson(String s) {
        return s == null ? "" : s.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}