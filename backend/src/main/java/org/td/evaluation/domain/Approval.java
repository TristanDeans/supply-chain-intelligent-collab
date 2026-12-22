package org.td.evaluation.domain;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.td.basic.domain.BaseDomain;

import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "审批单（评估人工确认 / 订单二次确认）")
public class Approval extends BaseDomain {

    @Schema(description = "EVALUATION/PO")
    private String bizType;

    @Schema(description = "评估 run_id 或订单 po_id")
    private Long bizId;

    @Schema(description = "PENDING/APPROVED/REJECTED")
    private String status;

    private Long approverId;

    private String comment;

    private LocalDateTime decidedAt;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
