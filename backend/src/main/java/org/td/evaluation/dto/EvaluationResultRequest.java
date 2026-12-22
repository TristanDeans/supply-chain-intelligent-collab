package org.td.evaluation.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Data
@Schema(description = "评估结论回写入参（AI → Java）")
public class EvaluationResultRequest {

    private List<EvaluationScoreItem> scores = new ArrayList<>();

    @Schema(description = "[{supplierId, supplierName, score, rank, reason}]")
    private List<Map<String, Object>> ranking = new ArrayList<>();

    @Schema(description = "风险提示列表")
    private List<Map<String, Object>> riskFlags = new ArrayList<>();

    private Long recommendedSupplierId;

    private String reportMd;

    private Map<String, Object> reportJson = new LinkedHashMap<>();
}
