package org.td.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
@Schema(description = "登录响应")
public class LoginResponse {

    private String token;

    private String tokenType = "Bearer";

    @Schema(description = "有效期（秒）")
    private Long expiresIn;

    private Long userId;

    private String username;

    private String realName;

    private List<String> roles = new ArrayList<>();

    private List<String> permissions = new ArrayList<>();
}
