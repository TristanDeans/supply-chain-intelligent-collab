package org.td.evaluation.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;

@Data
@Schema(description = "单条评分明细（AI 回写）")
public class EvaluationScoreItem {

    @JsonAlias("supplier_id")
    private Long supplierId;

    private String dimension;

    private BigDecimal weight;

    private BigDecimal score;

    private String reason;

    @JsonAlias("evidence")
    private Object evidence;

    @JsonAlias({"rating_snapshot", "ratingSnapshot"})
    private Object ratingSnapshot;
}
