package org.td.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
@Schema(description = "新建/编辑用户请求")
public class UserSaveRequest {

    private String username;

    @Schema(description = "新建时作为初始密码；编辑时不传")
    private String password;

    private String realName;

    private String email;

    private String phone;

    @Schema(description = "ACTIVE/DISABLED")
    private String status;

    private List<Long> roleIds = new ArrayList<>();
}
