package org.td.auth.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.td.auth.annotation.NoLogin;
import org.td.auth.dto.CurrentUserResponse;
import org.td.auth.dto.LoginRequest;
import org.td.auth.dto.LoginResponse;
import org.td.auth.service.IAuthService;
import org.td.util.AjaxResult;

@Tag(name = "登录认证")
@RestController
@RequestMapping("/api/auth")
public class LoginController {

    @Autowired
    private IAuthService authService;

    @Operation(summary = "登录")
    @NoLogin("登录接口，未登录用户必须能访问")
    @PostMapping("/login")
    public AjaxResult<LoginResponse> login(@RequestBody LoginRequest request, HttpServletRequest httpRequest) {
        try {
            return AjaxResult.success(authService.login(request, resolveIp(httpRequest)));
        } catch (IllegalArgumentException e) {
            return AjaxResult.error(401, e.getMessage());
        } catch (Exception e) {
            return AjaxResult.error("登录失败，请稍后重试");
        }
    }

    @Operation(summary = "登出")
    @NoLogin("登出只依赖请求头里的 token，token 失效也允许调用")
    @PostMapping("/logout")
    public AjaxResult<Void> logout(HttpServletRequest httpRequest) {
        String authorization = httpRequest.getHeader("Authorization");
        if (authorization != null && authorization.startsWith("Bearer ")) {
            authService.logout(authorization.substring(7).trim());
        }
        return AjaxResult.success();
    }

    @Operation(summary = "当前登录人")
    @GetMapping("/me")
    public AjaxResult<CurrentUserResponse> me() {
        try {
            return AjaxResult.success(authService.currentUser());
        } catch (IllegalArgumentException e) {
            return AjaxResult.error(401, e.getMessage());
        }
    }

    private String resolveIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
