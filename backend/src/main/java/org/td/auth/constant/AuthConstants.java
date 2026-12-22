package org.td.auth.constant;

/**
 * 鉴权常量：401/403 响应体统一从这里取，保证前后端结构一致。
 */
public final class AuthConstants {

    private AuthConstants() {
    }

    public static final String UNAUTHORIZED_MESSAGE = "登录已失效，请重新登录";

    /** {"success":false,"message":"登录已失效，请重新登录","code":401,"resultObj":null} */
    public static final String UNAUTHORIZED_BODY =
            "{\"success\":false,\"message\":\"" + UNAUTHORIZED_MESSAGE + "\",\"code\":401,\"resultObj\":null}";

    public static final String FORBIDDEN_MESSAGE = "无权访问该接口";

    /** {"success":false,"message":"无权访问该接口","code":403,"resultObj":null} */
    public static final String FORBIDDEN_BODY =
            "{\"success\":false,\"message\":\"" + FORBIDDEN_MESSAGE + "\",\"code\":403,\"resultObj\":null}";

    /** 权限码缓存 key 前缀 auth:perm:{userId} */
    public static final String REDIS_PERM_PREFIX = "auth:perm:";

    /** 登录失败计数 auth:fail:{username} */
    public static final String REDIS_FAIL_PREFIX = "auth:fail:";

    /** JWT 黑名单 auth:blacklist:{jti} */
    public static final String REDIS_BLACKLIST_PREFIX = "auth:blacklist:";
}
