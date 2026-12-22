package org.td.auth.context;

/**
 * 当前登录人上下文：拦截器解析 JWT 后写入，Controller/Service 通过它取当前用户。
 * 请求结束必须清理，避免线程池复用串数据。
 */
public final class LoginUserContext {

    private static final ThreadLocal<LoginUser> HOLDER = new ThreadLocal<>();

    private LoginUserContext() {
    }

    public static void set(LoginUser user) {
        HOLDER.set(user);
    }

    public static LoginUser get() {
        return HOLDER.get();
    }

    public static Long currentUserId() {
        LoginUser user = HOLDER.get();
        return user == null ? null : user.getUserId();
    }

    public static String currentUsername() {
        LoginUser user = HOLDER.get();
        return user == null ? null : user.getUsername();
    }

    public static void clear() {
        HOLDER.remove();
    }

    /**
     * 登录人信息。internal=true 表示 AI 服务回调（X-Operator-Id 作为 operatorId）。
     */
    public static class LoginUser {
        private final Long userId;
        private final String username;
        private final Long operatorId;
        private final boolean internal;

        public LoginUser(Long userId, String username, Long operatorId, boolean internal) {
            this.userId = userId;
            this.username = username;
            this.operatorId = operatorId;
            this.internal = internal;
        }

        public static LoginUser normal(Long userId, String username) {
            return new LoginUser(userId, username, userId, false);
        }

        public static LoginUser internal(Long operatorId) {
            return new LoginUser(operatorId, "ai-service", operatorId, true);
        }

        public Long getUserId() {
            return userId;
        }

        public String getUsername() {
            return username;
        }

        public Long getOperatorId() {
            return operatorId;
        }

        public boolean isInternal() {
            return internal;
        }
    }
}
