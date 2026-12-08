package com.cmart.billing.controller;

import com.cmart.billing.session.LoginSessionContext;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.*;

@RestController
@RequestMapping("/api/auth")
@CrossOrigin(origins = "*")
public class AuthController {

    private final JdbcTemplate jdbcTemplate;

    public AuthController(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public record LoginRequest(String username, String password, String deviceInfo) {}
    public record LogoutRequest(Long loginId, String sessionToken) {}

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody LoginRequest req) {
        if (req == null || req.username() == null || req.username().isBlank()
                || req.password() == null || req.password().isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "username and password are required"));
        }

        List users = jdbcTemplate.queryForList(
                "SELECT userid as id, username, password_hash, username full_name FROM user_name WHERE username = ? AND is_active = 1",
                req.username().trim()
        );

        if (users.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Invalid username or password"));
        }

        @SuppressWarnings("unchecked")
        Map<String, Object> user = (Map<String, Object>) users.get(0);
        String storedHash = Objects.toString(user.get("password_hash"), "").trim().toLowerCase(Locale.ROOT);
        String incomingHash = sha256(req.password());

        if (storedHash.isEmpty() || !storedHash.equals(incomingHash)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "Invalid username or password"));
        }

        Long userId = ((Number) user.get("id")).longValue();
        String username = Objects.toString(user.get("username"), "");
        String sessionJson = LoginSessionContext.buildSessionJson(userId);
        String sessionToken = UUID.randomUUID().toString();
        Timestamp now = Timestamp.valueOf(LocalDateTime.now());

        // Ek user ka ek hi active session rahe: purane open sessions close karein
        jdbcTemplate.update(
                "UPDATE login SET is_active = 0, log_out_time = COALESCE(log_out_time, ?) " +
                        "WHERE user_id = ? AND (is_active = 1 OR log_out_time IS NULL)",
                now, userId
        );

        jdbcTemplate.update(
                "INSERT INTO login (user_id, login_time, log_out_time, session_datails, session_token, is_active, device_info) " +
                        "VALUES (?, ?, NULL, CAST(? AS JSON), ?, 1, ?)",
                userId, now, sessionJson, sessionToken, req.deviceInfo()
        );

        Long loginId = jdbcTemplate.queryForObject("SELECT LAST_INSERT_ID()", Long.class);

        LoginSessionContext.setSession(
                new LoginSessionContext.SessionInfo(loginId, userId, username, sessionToken, sessionJson)
        );

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("loginId", loginId);
        resp.put("userId", userId);
        resp.put("username", username);
        resp.put("loginTime", now.toString());
        resp.put("sessionToken", sessionToken);
        resp.put("login_session", sessionJson);
        return ResponseEntity.ok(resp);
    }

    @PostMapping("/logout")
    public ResponseEntity<?> logout(@RequestBody(required = false) LogoutRequest req) {
        Timestamp now = Timestamp.valueOf(LocalDateTime.now());
        String token = (req != null && req.sessionToken() != null && !req.sessionToken().isBlank())
                ? req.sessionToken().trim()
                : null;
        Long loginId = (req != null && req.loginId() != null)
                ? req.loginId()
                : LoginSessionContext.getCurrentLoginId();

        if (token != null) {
            jdbcTemplate.update(
                    "UPDATE login SET log_out_time = ?, is_active = 0 WHERE session_token = ? AND log_out_time IS NULL",
                    now, token
            );
        } else if (loginId != null) {
            jdbcTemplate.update(
                    "UPDATE login SET log_out_time = ?, is_active = 0 WHERE login_id = ? AND log_out_time IS NULL",
                    now, loginId
            );
        }

        LoginSessionContext.clear();
        return ResponseEntity.ok(Map.of("message", "Logged out", "loggedOutAt", now.toString()));
    }

    private static String sha256(String rawPassword) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(rawPassword.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException("Failed to hash password with SHA-256", e);
        }
    }
}