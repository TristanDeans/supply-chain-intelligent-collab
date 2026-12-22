package org.td.auth.interceptor;

import io.jsonwebtoken.Claims;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import org.td.auth.annotation.InternalOnly;
import org.td.auth.annotation.NoLogin;
import org.td.auth.annotation.NoPermission;
import org.td.auth.annotation.RequiresPerm;
import org.td.auth.constant.AuthConstants;
import org.td.auth.context.LoginUserContext;
import org.td.auth.service.IPermCacheService;
import org.td.auth.util.JwtUtil;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;

/**
 * 注解驱动的认证与权限拦截器（无网关版）。
 *
 * 判定顺序：
 * 1. 清空上下文 → OPTIONS 放行 → 文档静态资源放行；
 * 2. handler 不是 HandlerMethod → 放行；
 * 3. @NoLogin → 放行；
 * 4. @InternalOnly → 校验 X-Internal-Key，通过后按 AI 服务身份放行；
 * 5. Authorization: Bearer → JWT 验签 → Redis 黑名单校验，失败写 401；
 * 6. @NoPermission → 放行；
 * 7. @RequiresPerm → 校验权限码，失败写 403；
 * 8. 未声明 → 只需登录。
 */
@Component
public class JwtAuthInterceptor implements HandlerInterceptor {

    private static final Logger log = LoggerFactory.getLogger(JwtAuthInterceptor.class);

    private static final List<String> STATIC_WHITELIST = Arrays.asList(
            "/doc.html",
            "/v3/api-docs/**",
            "/webjars/**",
            "/swagger-ui/**",
            "/favicon.ico",
            "/error"
    );

    private final AntPathMatcher pathMatcher = new AntPathMatcher();

    @Value("${td.internal-key}")
    private String internalKey;

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private IPermCacheService permCacheService;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        LoginUserContext.clear();

        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }

        String path = request.getRequestURI();
        for (String pattern : STATIC_WHITELIST) {
            if (pathMatcher.match(pattern, path)) {
                return true;
            }
        }

        if (!(handler instanceof HandlerMethod handlerMethod)) {
            return true;
        }

        if (hasAnnotation(handlerMethod, NoLogin.class)) {
            return true;
        }

        // AI 服务回调：只认内部密钥，不要求用户 JWT
        if (hasAnnotation(handlerMethod, InternalOnly.class)) {
            String key = request.getHeader("X-Internal-Key");
            if (internalKey.equals(key)) {
                LoginUserContext.set(LoginUserContext.LoginUser.internal(parseOperatorId(request)));
                return true;
            }
            writeUnauthorized(response);
            return false;
        }

        // 用户请求：解析 Bearer token
        String authorization = request.getHeader("Authorization");
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            writeUnauthorized(response);
            return false;
        }
        String token = authorization.substring(7).trim();
        Claims claims;
        try {
            claims = jwtUtil.parse(token);
        } catch (Exception e) {
            writeUnauthorized(response);
            return false;
        }

        // 登出黑名单
        try {
            String jti = claims.getId();
            if (jti != null && Boolean.TRUE.equals(stringRedisTemplate.hasKey(AuthConstants.REDIS_BLACKLIST_PREFIX + jti))) {
                writeUnauthorized(response);
                return false;
            }
        } catch (Exception e) {
            log.warn("黑名单校验失败，按未拉黑处理：{}", e.getMessage());
        }

        Long userId = Long.valueOf(claims.getSubject());
        String username = claims.get("username", String.class);
        LoginUserContext.set(LoginUserContext.LoginUser.normal(userId, username));

        if (hasAnnotation(handlerMethod, NoPermission.class)) {
            return true;
        }

        RequiresPerm requiresPerm = handlerMethod.getMethodAnnotation(RequiresPerm.class);
        if (requiresPerm == null) {
            requiresPerm = handlerMethod.getBeanType().getAnnotation(RequiresPerm.class);
        }
        if (requiresPerm == null) {
            return true;
        }

        boolean allowed;
        try {
            allowed = permCacheService.permCodesOf(userId).contains(requiresPerm.value());
        } catch (Exception e) {
            // fail-closed：权限数据取不到时宁可拒绝
            log.error("权限校验异常，按无权限处理：userId={}, perm={}", userId, requiresPerm.value(), e);
            allowed = false;
        }
        if (!allowed) {
            writeForbidden(response);
            return false;
        }
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        LoginUserContext.clear();
    }

    private Long parseOperatorId(HttpServletRequest request) {
        String operatorId = request.getHeader("X-Operator-Id");
        if (operatorId == null || operatorId.isBlank()) {
            return null;
        }
        try {
            return Long.valueOf(operatorId.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private boolean hasAnnotation(HandlerMethod handlerMethod, Class<? extends java.lang.annotation.Annotation> type) {
        return handlerMethod.hasMethodAnnotation(type) || handlerMethod.getBeanType().isAnnotationPresent(type);
    }

    private void writeUnauthorized(HttpServletResponse response) throws IOException {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(AuthConstants.UNAUTHORIZED_BODY);
        response.getWriter().flush();
    }

    private void writeForbidden(HttpServletResponse response) throws IOException {
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(AuthConstants.FORBIDDEN_BODY);
        response.getWriter().flush();
    }
}
