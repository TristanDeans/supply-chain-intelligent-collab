package org.td.auth.service;

import org.td.auth.dto.CurrentUserResponse;
import org.td.auth.dto.LoginRequest;
import org.td.auth.dto.LoginResponse;

public interface IAuthService {

    /**
     * 登录：校验密码、记录失败次数、签发 JWT、写登录审计。
     */
    LoginResponse login(LoginRequest request, String ip);

    /**
     * 登出：把 jti 写入 Redis 黑名单，直到 token 自然过期。
     */
    void logout(String token);

    /**
     * 当前登录人：从 LoginUserContext 取 userId，再查角色与权限码。
     */
    CurrentUserResponse currentUser();
}
