package org.td.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "登录请求")
public class LoginRequest {

    @Schema(description = "登录名", example = "admin")
    private String username;

    @Schema(description = "密码", example = "admin123")
    private String password;
}
