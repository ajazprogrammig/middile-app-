package com.cmart.billing.service;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import org.springframework.stereotype.Service;

import com.cmart.billing.entity.UserName;
import com.cmart.billing.repository.UserNameRepository;
import com.cmart.billing.dto.LoginRequest;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

@Service
public class AuthService {

    private final UserNameRepository userNameRepository;
    private final JsonMapper jsonMapper;

    public AuthService(UserNameRepository userNameRepository) {
        this.userNameRepository = userNameRepository;
        this.jsonMapper = JsonMapper.builder()
                .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .build();
    }

    public AuthOutcome authenticate(String rawJson) throws Exception {
        LoginRequest req = jsonMapper.readValue(rawJson, LoginRequest.class);
        Map<String, Object> body = new LinkedHashMap<>();

        if (req.getEmailId() == null || req.getEmailId().isBlank()
                || req.getPassword() == null || req.getPassword().isBlank()) {
            body.put("success", false);
            body.put("message", "Email ID and password are required");
            return new AuthOutcome(400, body, null);
        }

        Optional<UserName> userOpt = userNameRepository.findByEmailIdAndIsActiveAndIsDeleted(
                req.getEmailId().trim(), 1, 0);

        if (userOpt.isEmpty() || !userOpt.get().getPasswordHash().equals(req.getPassword())) {
            body.put("success", false);
            body.put("message", "Invalid email ID or password");
            return new AuthOutcome(401, body, null);
        }

        UserName user = userOpt.get();
        body.put("success", true);
        body.put("message", "Login successful");
        body.put("userid", user.getUserid());
        body.put("emailId", user.getEmailId());
        body.put("redirectUrl", "/welcome");
        return new AuthOutcome(200, body, user);
    }

    public record AuthOutcome(int statusCode, Map<String, Object> body, UserName authenticatedUser) {}
}
