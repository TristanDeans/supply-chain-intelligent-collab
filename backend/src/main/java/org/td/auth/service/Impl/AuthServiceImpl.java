package org.td.auth.service.Impl;

import io.jsonwebtoken.Claims;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.td.auth.constant.AuthConstants;
import org.td.auth.context.LoginUserContext;
import org.td.auth.domain.SysUser;
import org.td.auth.dto.CurrentUserResponse;
import org.td.auth.dto.LoginRequest;
import org.td.auth.dto.LoginResponse;
import org.td.auth.mapper.SysRoleMapper;
import org.td.auth.mapper.SysUserMapper;
import org.td.auth.service.IAuditLogService;
import org.td.auth.service.IAuthService;
import org.td.auth.service.IPermCacheService;
import org.td.auth.util.JwtUtil;
import org.td.auth.util.PasswordUtil;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * 登录/登出/当前用户。登录失败计数、JWT 签发、审计都在这里收口。
 */
@Service
public class AuthServiceImpl implements IAuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthServiceImpl.class);

    private static final String BAD_CREDENTIALS = "账号或密码错误";
    private static final int MAX_FAIL_TIMES = 5;
    private static final long FAIL_LOCK_SECONDS = 300L;

    @Autowired
    private SysUserMapper userMapper;

    @Autowired
    private SysRoleMapper roleMapper;

    @Autowired
    private IPermCacheService permCacheService;

    @Autowired
    private IAuditLogService auditLogService;

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @Override
    public LoginResponse login(LoginRequest request, String ip) {
        String username = request.getUsername() == null ? "" : request.getUsername().trim();
        String password = request.getPassword();

        if (username.isEmpty()) {
            throw new IllegalArgumentException("请输入用户名");
        }
        if (password == null || password.isEmpty()) {
            throw new IllegalArgumentException("请输入密码");
        }

        if (isLoginLocked(username)) {
            throw new IllegalArgumentException("密码错误次数过多，请 5 分钟后再试");
        }

        SysUser user = userMapper.loadByUsername(username);
        if (user == null) {
            throw new IllegalArgumentException(BAD_CREDENTIALS);
        }
        if (!"ACTIVE".equals(user.getStatus())) {
            throw new IllegalArgumentException("账号已禁用");
        }
        if (!PasswordUtil.matches(password, user.getPasswordHash())) {
            increaseFailTimes(username);
            throw new IllegalArgumentException(BAD_CREDENTIALS);
        }
        clearFailTimes(username);

        String token = jwtUtil.issue(user.getId(), 0L, 1, user.getUsername(), null);
        userMapper.updateLastLoginAt(user.getId(), LocalDateTime.now());

        List<String> roles = roleMapper.loadRoleCodesByUserId(user.getId());
        Set<String> perms = permCacheService.permCodesOf(user.getId());

        auditLogService.record(user.getId(), user.getUsername(), "LOGIN", "auth",
                user.getId(), java.util.Map.of("ip", ip == null ? "" : ip), ip);

        LoginResponse response = new LoginResponse();
        response.setToken(token);
        response.setExpiresIn(jwtUtil.getExpireSeconds());
        response.setUserId(user.getId());
        response.setUsername(user.getUsername());
        response.setRealName(user.getRealName());
        response.setRoles(roles == null ? new ArrayList<>() : roles);
        response.setPermissions(new ArrayList<>(perms));
        return response;
    }

    @Override
    public void logout(String token) {
        try {
            Claims claims = jwtUtil.parse(token);
            String jti = claims.getId();
            if (jti == null || claims.getExpiration() == null) {
                return;
            }
            long ttlMillis = claims.getExpiration().getTime() - System.currentTimeMillis();
            if (ttlMillis > 0) {
                stringRedisTemplate.opsForValue().set(
                        AuthConstants.REDIS_BLACKLIST_PREFIX + jti, "1", ttlMillis, TimeUnit.MILLISECONDS);
            }
        } catch (Exception e) {
            log.warn("登出解析 token 失败，忽略：{}", e.getMessage());
        }
    }

    @Override
    public CurrentUserResponse currentUser() {
        Long userId = LoginUserContext.currentUserId();
        if (userId == null) {
            throw new IllegalArgumentException(AuthConstants.UNAUTHORIZED_MESSAGE);
        }
        SysUser user = userMapper.loadById(userId);
        if (user == null) {
            throw new IllegalArgumentException("用户不存在");
        }

        CurrentUserResponse response = new CurrentUserResponse();
        response.setUserId(user.getId());
        response.setUsername(user.getUsername());
        response.setRealName(user.getRealName());
        List<String> roles = roleMapper.loadRoleCodesByUserId(user.getId());
        response.setRoles(roles == null ? new ArrayList<>() : roles);

        // 权限查询失败只降级为空权限，不能让 /me 变成 401/500
        try {
            response.setPermissions(new ArrayList<>(permCacheService.permCodesOf(user.getId())));
        } catch (Exception e) {
            log.warn("权限查询失败，按空权限处理：userId={}", userId, e);
            response.setPermissions(new ArrayList<>());
        }
        return response;
    }

    private boolean isLoginLocked(String username) {
        try {
            String value = stringRedisTemplate.opsForValue().get(AuthConstants.REDIS_FAIL_PREFIX + username);
            return value != null && Integer.parseInt(value) >= MAX_FAIL_TIMES;
        } catch (Exception e) {
            // Redis 不可用时降级放行，避免登录整体不可用
            return false;
        }
    }

    private void increaseFailTimes(String username) {
        try {
            String key = AuthConstants.REDIS_FAIL_PREFIX + username;
            Long count = stringRedisTemplate.opsForValue().increment(key);
            if (count != null && count == 1) {
                stringRedisTemplate.expire(key, FAIL_LOCK_SECONDS, TimeUnit.SECONDS);
            }
        } catch (Exception e) {
            log.warn("记录登录失败次数失败，已忽略：username={}", username, e);
        }
    }

    private void clearFailTimes(String username) {
        try {
            stringRedisTemplate.delete(AuthConstants.REDIS_FAIL_PREFIX + username);
        } catch (Exception e) {
            log.warn("清理登录失败次数失败，已忽略：username={}", username, e);
        }
    }
}
