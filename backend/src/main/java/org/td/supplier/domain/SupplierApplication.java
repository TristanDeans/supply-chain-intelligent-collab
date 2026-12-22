package org.td.supplier.domain;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.td.basic.domain.BaseDomain;

import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "供应商注册申请")
public class SupplierApplication extends BaseDomain {

    private Long supplierId;

    private String applicantName;

    @Schema(description = "提交表单快照 JSON")
    private String payload;

    @Schema(description = "PENDING/APPROVED/REJECTED")
    private String status;

    private Long reviewerId;

    private String reviewComment;

    private LocalDateTime reviewedAt;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
