package org.td.auth.domain;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.td.basic.domain.BaseDomain;

import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "操作审计")
public class AuditLog extends BaseDomain {

    private Long userId;

    private String username;

    @Schema(description = "CREATE/UPDATE/DELETE/LOGIN/APPROVE/EXPIRE 等")
    private String action;

    @Schema(description = "资源类型，如 supplier/purchase_order/stock")
    private String resourceType;

    private String resourceId;

    @Schema(description = "JSON 详情")
    private String detail;

    private String ip;

    private LocalDateTime createdAt;
}
