package com.cmart.billing.service;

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
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {

        ContentCachingRequestWrapper wrappedReq = (request instanceof ContentCachingRequestWrapper)
                ? (ContentCachingRequestWrapper) request
                : new ContentCachingRequestWrapper(request);

        String path = wrappedReq.getRequestURI();

        if (!path.startsWith("/api/") || "/api/auth/login".equals(path)) {
            try {
                chain.doFilter(wrappedReq, response);
            } finally {
                logRequest(wrappedReq, "anonymous");
            }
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
            rejectUnauthorized(response, "Session inactive or logged out");
            return;
        }

        Map<String, Object> r = (Map<String, Object>) rows.get(0);
        Long userId = r.get("user_id") != null ? ((Number) r.get("user_id")).longValue() : null;
        if (userId != null) {
            wrappedReq.setAttribute(RequestGateService.REQ_RESOLVED_USER_ID_ATTR, userId);
        }

        try {
            chain.doFilter(wrappedReq, response);
        } finally {
            logRequest(wrappedReq, userId != null ? String.valueOf(userId) : "anonymous");
        }
    }

    private String extractToken(HttpServletRequest req) {
        String bearer = req.getHeader("Authorization");
        if (bearer != null && bearer.startsWith("Bearer ")) {
            String t = bearer.substring(7).trim();
            if (!t.isEmpty()) {
                return t;
            }
        }
        String custom = req.getHeader("X-Session-Token");
        if (custom != null && !custom.trim().isEmpty()) {
            return custom.trim();
        }
        return null;
    }

    private void logRequest(ContentCachingRequestWrapper req, String createdBy) {
        byte[] buf = req.getContentAsByteArray();
        String body = (buf != null && buf.length > 0)
                ? new String(buf, StandardCharsets.UTF_8)
                : "{}";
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
        if (res.isCommitted()) {
            return;
        }
        res.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        res.setContentType("application/json;charset=UTF-8");
        res.getWriter().write("{\"error\":\"" + escapeJson(msg) + "\",\"redirectToLogin\":true}");
    }

    private String escapeJson(String s) {
        return s == null ? "" : s.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}