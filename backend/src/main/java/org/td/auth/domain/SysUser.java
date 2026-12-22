package org.td.auth.domain;

import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.td.basic.domain.BaseDomain;

import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "系统用户")
public class SysUser extends BaseDomain {

    @Schema(description = "登录名")
    private String username;

    @JsonIgnore
    @Schema(description = "BCrypt 密码")
    private String passwordHash;

    @Schema(description = "姓名")
    private String realName;

    private String email;

    private String phone;

    @Schema(description = "ACTIVE/DISABLED")
    private String status;

    private LocalDateTime lastLoginAt;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    private Integer deleted;
}
