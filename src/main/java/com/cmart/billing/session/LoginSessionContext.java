package com.cmart.billing.session;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.util.Objects;

public final class LoginSessionContext {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final ThreadLocal<SessionInfo> THREAD_SESSION = new ThreadLocal<>();
    private static volatile SessionInfo latestGlobalSession = null;

    private LoginSessionContext() {}

    public record SessionInfo(
            Long loginId,
            Long userId,
            String username,
            String sessionToken,
            String sessionDetailsJson
    ) {}

    public static String buildSessionJson(Long userId) {
        long uid = Objects.requireNonNullElse(userId, 1L);
        ObjectNode node = MAPPER.createObjectNode();
        node.put("userid", uid);
        return node.toString(); // {"userid":1}
    }

    public static void setSession(SessionInfo info) {
        THREAD_SESSION.set(info);
        latestGlobalSession = info;
    }

    public static SessionInfo getSession() {
        SessionInfo local = THREAD_SESSION.get();
        return local != null ? local : latestGlobalSession;
    }

    public static String getLoginSessionJson() {
        SessionInfo current = getSession();
        return current != null ? current.sessionDetailsJson() : buildSessionJson(1L);
    }

    public static Long getCurrentUserId() {
        SessionInfo current = getSession();
        return current != null ? current.userId() : 1L;
    }

    public static Long getCurrentLoginId() {
        SessionInfo current = getSession();
        return current != null ? current.loginId() : null;
    }

    public static void clear() {
        THREAD_SESSION.remove();
        latestGlobalSession = null;
    }
}