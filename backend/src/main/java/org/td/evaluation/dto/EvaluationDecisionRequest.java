package org.td.evaluation.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "人工确认/驳回入参")
public class EvaluationDecisionRequest {

    @Schema(description = "确认备注；驳回时必填原因")
    private String comment;
}
