package org.td.evaluation.domain;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.td.basic.domain.BaseDomain;

import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "比选结论与报告")
public class EvaluationResult extends BaseDomain {

    private Long runId;

    private Long demandId;

    private Long recommendedSupplierId;

    @Schema(description = "[{supplierId, supplierName, score, rank, reason}]，同时作为替补顺序")
    private String ranking;

    @Schema(description = "风险提示 JSON 数组")
    private String riskFlags;

    @Schema(description = "AI 比选报告（Markdown）")
    private String reportMd;

    @Schema(description = "结构化报告 JSON（前端图表用）")
    private String reportJson;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
