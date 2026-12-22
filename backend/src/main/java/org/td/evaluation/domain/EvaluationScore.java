package org.td.evaluation.domain;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.td.basic.domain.BaseDomain;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "评估评分明细（一家供应商一个维度一行）")
public class EvaluationScore extends BaseDomain {

    private Long runId;

    private Long supplierId;

    @Schema(description = "price/qualification/delivery/quality/history/risk")
    private String dimension;

    private BigDecimal weight;

    private BigDecimal score;

    @Schema(description = "得分依据")
    private String reason;

    @Schema(description = "引用来源 JSON：报价 ID、资质、命中片段")
    private String evidence;

    @Schema(description = "评估时的评级快照 JSON")
    private String ratingSnapshot;

    private LocalDateTime createdAt;

    @Schema(description = "前端展示用：供应商名称")
    private String supplierName;
}
