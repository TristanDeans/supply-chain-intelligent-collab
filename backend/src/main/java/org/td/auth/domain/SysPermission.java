package org.td.auth.domain;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.td.basic.domain.BaseDomain;

import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "权限点")
public class SysPermission extends BaseDomain {

    @Schema(description = "权限码，如 supplier:audit")
    private String code;

    private String name;

    private String description;

    private LocalDateTime createdAt;
}
