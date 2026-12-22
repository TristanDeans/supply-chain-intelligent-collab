package org.td.evaluation.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "发起 AI 评估入参")
public class EvaluationStartRequest {

    private Long demandId;

    @Schema(description = "报价截止小时数，默认 72")
    private Integer deadlineHours;
}
