package com.cmart.billing.security;

import com.cmart.billing.session.LoginSessionContext;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingRequestWrapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Component
public class SessionAndAuditFilter extends OncePerRequestFilter {

    private final JdbcTemplate jdbcTemplate;

    public SessionAndAuditFilter(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {

        ContentCachingRequestWrapper wrappedReq = new ContentCachingRequestWrapper(request);
        String path = wrappedReq.getRequestURI();

        if (!path.startsWith("/api/") || "/api/auth/login".equals(path)) {
            chain.doFilter(wrappedReq, response);
            logRequest(wrappedReq, "anonymous");
            return;
        }

        String token = extractToken(wrappedReq);
        if (token == null || token.isBlank()) {
            rejectUnauthorized(response, "Missing session token");
            return;
        }

        List rows = jdbcTemplate.queryForList(
                "SELECT login_id, user_id, session_datails FROM login " +
                        "WHERE session_token = ? AND is_active = 1 AND log_out_time IS NULL",
                token.trim()
        );

        if (rows.isEmpty()) {
            LoginSessionContext.clear();
            rejectUnauthorized(response, "Session inactive or logged out");
            return;
        }

        @SuppressWarnings("unchecked")
        Map<String, Object> row = (Map<String, Object>) rows.get(0);
        Long loginId = ((Number) row.get("login_id")).longValue();
        Long userId = ((Number) row.get("user_id")).longValue();
        String sessionJson = String.valueOf(row.get("session_datails"));

        LoginSessionContext.setSession(
                new LoginSessionContext.SessionInfo(loginId, userId, String.valueOf(userId), token, sessionJson)
        );

        try {
            chain.doFilter(wrappedReq, response);
        } finally {
            logRequest(wrappedReq, String.valueOf(userId));
            LoginSessionContext.clear();
        }
    }

    private String extractToken(HttpServletRequest req) {
        String bearer = req.getHeader("Authorization");
        if (bearer != null && bearer.startsWith("Bearer ")) {
            return bearer.substring(7).trim();
        }
        String custom = req.getHeader("X-Session-Token");
        return custom != null ? custom.trim() : null;
    }

    private void logRequest(ContentCachingRequestWrapper req, String createdBy) {
        byte[] buf = req.getContentAsByteArray();
        String body = buf.length > 0 ? new String(buf, StandardCharsets.UTF_8) : "{}";
        String endpoint = req.getMethod() + " " + req.getRequestURI();

        System.out.println("[API REQUEST] " + endpoint + " | by=" + createdBy + " | payload=" + body);

        try {
            jdbcTemplate.update(
                    "INSERT INTO request_log (created_by, created_datetime, endpoint, request_json) VALUES (?, ?, ?, ?)",
                    createdBy, Timestamp.valueOf(LocalDateTime.now()), endpoint, body
            );
        } catch (Exception ex) {
            System.err.println("[REQUEST_LOG ERROR] " + ex.getMessage());
        }
    }

    private void rejectUnauthorized(HttpServletResponse res, String msg) throws IOException {
        res.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        res.setContentType("application/json");
        res.getWriter().write("{\"error\":\"" + msg + "\",\"redirectToLogin\":true}");
    }
}