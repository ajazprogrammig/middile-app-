package com.cmart.billing.service;

import com.cmart.billing.controller.ApiRoutes;
import com.cmart.billing.dto.AddBatchRequest;
import com.cmart.billing.dto.AddQrCodeRequest;
import com.cmart.billing.dto.SaleRequest;
import com.cmart.billing.entity.Product;
import com.cmart.billing.entity.ScanedQrcod;
import com.cmart.billing.entity.UserName;
import com.cmart.billing.repository.ScanedQrcodRepository;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.util.StreamUtils;

import java.io.IOException;
import java.io.InputStream;
import java.sql.Timestamp;
import java.util.LinkedHashMap;
import java.util.Map;

import static com.cmart.billing.util.Common.resolveMaxInactiveInterval;

@Component
public class RouteDispatchHelper {

    public interface JsonWriter {
        void write(HttpServletResponse response, int statusCode, Object body) throws IOException;
    }

    private final AuthService authService;
    private final BatchLookupService batchLookupService;
    private final BatchSaleService batchSaleService;
    private final RequestGateService requestGateService;
    private final ProductService productService;
    private final SaleService saleService;
    private final ScanedQrcodRepository scanedQrcodRepository;
    private final JsonMapper jsonMapper;

    public RouteDispatchHelper(AuthService authService,
                               BatchLookupService batchLookupService,
                               BatchSaleService batchSaleService,
                               RequestGateService requestGateService,
                               ProductService productService,
                               SaleService saleService,
                               ScanedQrcodRepository scanedQrcodRepository) {
        this.authService = authService;
        this.batchLookupService = batchLookupService;
        this.batchSaleService = batchSaleService;
        this.requestGateService = requestGateService;
        this.productService = productService;
        this.saleService = saleService;
        this.scanedQrcodRepository = scanedQrcodRepository;
        this.jsonMapper = JsonMapper.builder()
                .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .build();
    }

    public String resolvePageRoute(String uri, HttpServletRequest request, HttpSession session) {
        if (ApiRoutes.ROUTE_ROOT.equals(uri)) return "login";
        boolean loggedIn = isLoggedIn(request, session);
        if (ApiRoutes.ROUTE_WELCOME.equals(uri) || ApiRoutes.ROUTE_WELCOME_HTML.equals(uri)
                || ApiRoutes.ROUTE_SUPPLIERS.equals(uri) || ApiRoutes.WORKSPACE_PAGES.contains(uri)) {
            return loggedIn ? "welcome" : "redirect:" + ApiRoutes.ROUTE_ROOT;
        }
        if (ApiRoutes.ROUTE_QRCODE.equals(uri)) {
            return loggedIn ? "index" : "redirect:" + ApiRoutes.ROUTE_ROOT;
        }
        if (ApiRoutes.ROUTE_GET_PRODUCT.equals(uri) || ApiRoutes.ROUTE_GET_PRODUCT_HTML.equals(uri)
                || ApiRoutes.ROUTE_PRODUCTS_PAGE.equals(uri)) {
            return loggedIn ? "get-product" : "redirect:" + ApiRoutes.ROUTE_ROOT;
        }
        return null;
    }

    public Object handleAuthLogin(HttpServletRequest request, HttpServletResponse response, HttpSession session,
                                  String method, String uri, String rawBody, String createdByHeader,
                                  JsonWriter jsonWriter) throws Exception {
        AuthService.AuthOutcome outcome = authService.authenticate(rawBody);
        UserName authUser = outcome.authenticatedUser();
        if (authUser != null && session != null) {
            session.setAttribute(ApiRoutes.SESSION_USER_KEY, authUser.getEmailId());
            session.setAttribute(RequestGateService.SESSION_USER_ID_ATTR, authUser.getUserid());
            session.setMaxInactiveInterval(resolveMaxInactiveInterval());
        }
        jsonWriter.write(response, outcome.statusCode(), outcome.body());
        requestGateService.recordAndValidateOutgoingResponse(
                request, response, session, method, uri, outcome.body(), createdByHeader
        );
        return null;
    }

    public Object handleAuthLogout(HttpServletRequest request, HttpServletResponse response, HttpSession session,
                                   String method, String uri, String rawBody, String createdByHeader,
                                   JsonWriter jsonWriter) throws IOException {
        Map<String, Object> body = readJsonMap(rawBody);
        String token = body.get("sessionToken") != null
                ? body.get("sessionToken").toString().trim()
                : (session != null && session.getAttribute(RequestGateService.SESSION_TOKEN_ATTR) != null
                ? session.getAttribute(RequestGateService.SESSION_TOKEN_ATTR).toString().trim()
                : request.getHeader("X-Session-Token"));
        Long loginId = body.get("loginId") != null
                ? parseLongParam(body.get("loginId").toString())
                : (session != null && session.getAttribute("LoginId") != null
                ? parseLongParam(session.getAttribute("LoginId").toString())
                : null);

        Timestamp loggedOutAt = batchLookupService.deactivateLoginSession(token, loginId);
        if (session != null) session.invalidate();

        Cookie cookie = new Cookie(ApiRoutes.SESSION_TOKEN_COOKIE, "");
        cookie.setPath("/");
        cookie.setMaxAge(0);
        response.addCookie(cookie);

        Map<String, Object> logoutResp = Map.of("message", "Logged out", "loggedOutAt", loggedOutAt.toString());
        jsonWriter.write(response, 200, logoutResp);
        requestGateService.recordAndValidateOutgoingResponse(
                request, response, session, method, uri, logoutResp, createdByHeader
        );
        return null;
    }

    public Object handleSessionCheck(HttpServletRequest request, HttpServletResponse response, HttpSession session,
                                     String method, String uri, String createdByHeader,
                                     JsonWriter jsonWriter) throws IOException {
        Long userId = RequestGateService.resolveUserId(request, session);
        Object email = session != null ? session.getAttribute(ApiRoutes.SESSION_USER_KEY) : null;
        if (userId == null && email == null) {
            jsonWriter.write(response, 401, Map.of("authenticated", false));
        } else {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("authenticated", true);
            body.put("emailId", email != null ? email.toString() : "");
            body.put("UserId", userId);
            body.put("loginId", session != null ? session.getAttribute("LoginId") : null);
            jsonWriter.write(response, 200, body);
        }
        requestGateService.recordAndValidateOutgoingResponse(
                request, response, session, method, uri, "session-check", createdByHeader
        );
        return null;
    }

    public Object dispatchApiRoutes(HttpServletRequest request, HttpServletResponse response, HttpSession session,
                                    String method, String uri, String rawBody, String createdByHeader,
                                    JsonWriter jsonWriter) throws Exception {
        if ("GET".equalsIgnoreCase(method) && (ApiRoutes.API_BATCHES + "/lookup").equals(uri)) {
            String qrCode = request.getParameter("qrCode") != null ? request.getParameter("qrCode").trim() : "";
            if (qrCode.isEmpty()) {
                jsonWriter.write(response, 400, Map.of("error", "qrCode is required"));
                return "handled";
            }
            Map<String, Object> lookupBody = batchLookupService.lookupByQrCode(qrCode);
            jsonWriter.write(response, 200, lookupBody);
            requestGateService.recordAndValidateOutgoingResponse(request, response, session, method, uri, lookupBody, createdByHeader);
            return "handled";
        }

        if ("GET".equalsIgnoreCase(method) && ApiRoutes.API_PRODUCTS_SEARCH.equals(uri)) {
            Object resBody = productService.searchProducts(
                    parseLongParam(request.getParameter("productId")),
                    request.getParameter("productName")
            );
            jsonWriter.write(response, 200, resBody);
            requestGateService.recordAndValidateOutgoingResponse(request, response, session, method, uri, resBody, createdByHeader);
            return "handled";
        }

        if (uri.startsWith(ApiRoutes.API_PRODUCTS)) {
            Long id = parseTrailingId(uri, ApiRoutes.API_PRODUCTS);
            if ("GET".equalsIgnoreCase(method) && id != null) {
                Product p = productService.getById(id);
                jsonWriter.write(response, 200, p);
                requestGateService.recordAndValidateOutgoingResponse(request, response, session, method, uri, p, createdByHeader);
                return "handled";
            }
            if ("POST".equalsIgnoreCase(method) && id == null) {
                Product created = productService.createProduct(jsonMapper.readValue(rawBody, Product.class));
                jsonWriter.write(response, 201, created);
                requestGateService.recordAndValidateOutgoingResponse(request, response, session, method, uri, created, createdByHeader);
                return "handled";
            }
        }

        if ("POST".equalsIgnoreCase(method) && ApiRoutes.API_ADD_QRCODE.equals(uri)) {
            return handleAddQrCode(request, response, session, method, uri, rawBody, createdByHeader, jsonWriter);
        }

        if ("POST".equalsIgnoreCase(method) && ApiRoutes.API_ADD_BATCH.equals(uri)) {
            AddBatchRequest req = jsonMapper.readValue(rawBody, AddBatchRequest.class);
            Long sessionUserId = RequestGateService.resolveUserId(request, session);
            BatchSaleService.BatchSaleOutcome outcome = batchSaleService.processBatchSale(req, sessionUserId);
            jsonWriter.write(response, outcome.statusCode(), outcome.body());
            requestGateService.recordAndValidateOutgoingResponse(
                    request, response, session, method, uri, outcome.body(), createdByHeader
            );
            return "handled";
        }

        if ("POST".equalsIgnoreCase(method)
                && (ApiRoutes.API_SALES_CREATE.equals(uri) || ApiRoutes.API_SALES.equals(uri))) {
            Object saleResp = saleService.create(jsonMapper.readValue(rawBody, SaleRequest.class));
            jsonWriter.write(response, 201, saleResp);
            requestGateService.recordAndValidateOutgoingResponse(request, response, session, method, uri, saleResp, createdByHeader);
            return "handled";
        }
        return null;
    }

    public Object handleAddQrCode(HttpServletRequest request, HttpServletResponse response, HttpSession session,
                                  String method, String uri, String rawBody, String createdByHeader,
                                  JsonWriter jsonWriter) throws IOException {
        AddQrCodeRequest req = jsonMapper.readValue(rawBody, AddQrCodeRequest.class);
        String code = req != null && req.getQ_rcode() != null ? req.getQ_rcode().trim() : "";
        if (code.isEmpty()) {
            jsonWriter.write(response, 400, Map.of("message", "q_rcode is required"));
            return "handled";
        }
        if (scanedQrcodRepository.existsByqRcode(code)) {
            jsonWriter.write(response, 409, Map.of(
                    "alreadySaved", true,
                    "q_rcode", code,
                    "message", "Ye already saved QR code hai"
            ));
            return "handled";
        }

        Long sessionUserId = RequestGateService.resolveUserId(request, session);
        if (sessionUserId == null && req != null && req.getUserid() != null) {
            sessionUserId = req.getUserid();
        }

        ScanedQrcod entity = new ScanedQrcod();
        entity.setqRcode(code);
        entity.setDateTime(req.getDate_time() != null ? req.getDate_time() : System.currentTimeMillis());
        entity.setStatus(req.getStatus() != null ? req.getStatus() : 0);
        entity.setUserid(sessionUserId != null ? sessionUserId : 1L);

        ScanedQrcod saved = scanedQrcodRepository.save(entity);
        jsonWriter.write(response, 201, saved);
        requestGateService.recordAndValidateOutgoingResponse(request, response, session, method, uri, saved, createdByHeader);
        return "handled";
    }

    public boolean isStaticAssetUri(String uri) {
        return uri.startsWith("/css/") || uri.startsWith("/js/") || uri.startsWith("/images/");
    }

    public void serveStaticResource(String uri, HttpServletResponse response) throws IOException {
        String cleanPath = uri.replaceFirst("^/+", "");
        if (cleanPath.contains("..")) {
            response.setStatus(400);
            return;
        }
        ClassPathResource resource = new ClassPathResource("static/" + cleanPath);
        if (!resource.exists() || !resource.isReadable()) {
            response.setStatus(404);
            return;
        }
        response.setStatus(200);
        try (InputStream in = resource.getInputStream()) {
            StreamUtils.copy(in, response.getOutputStream());
        }
    }

    private boolean isLoggedIn(HttpServletRequest request, HttpSession session) {
        return RequestGateService.resolveUserId(request, session) != null
                || (session != null && session.getAttribute(ApiRoutes.SESSION_USER_KEY) != null);
    }

    private Long parseTrailingId(String uri, String basePath) {
        if (!uri.startsWith(basePath + "/")) return null;
        String tail = uri.substring((basePath + "/").length());
        if (tail.isBlank() || tail.contains("/")) return null;
        try {
            return Long.parseLong(tail.trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private Long parseLongParam(String val) {
        if (val == null || val.isBlank()) return null;
        try {
            return Long.parseLong(val.trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private Map<String, Object> readJsonMap(String rawBody) {
        if (rawBody == null || rawBody.isBlank()) return new LinkedHashMap<>();
        try {
            return jsonMapper.readValue(rawBody, Map.class);
        } catch (Exception ex) {
            return new LinkedHashMap<>();
        }
    }
}

