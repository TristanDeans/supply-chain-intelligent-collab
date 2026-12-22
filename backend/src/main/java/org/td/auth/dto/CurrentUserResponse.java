package org.td.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
@Schema(description = "当前登录人")
public class CurrentUserResponse {

    private Long userId;

    private String username;

    private String realName;

    private List<String> roles = new ArrayList<>();

    private List<String> permissions = new ArrayList<>();
}
