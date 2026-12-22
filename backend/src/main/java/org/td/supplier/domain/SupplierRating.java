package org.td.supplier.domain;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.td.basic.domain.BaseDomain;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "供应商评级快照")
public class SupplierRating extends BaseDomain {

    private Long supplierId;

    @Schema(description = "资质分")
    private BigDecimal qualificationScore;

    @Schema(description = "履约分，冷启动为空")
    private BigDecimal performanceScore;

    @Schema(description = "综合分")
    private BigDecimal totalScore;

    @Schema(description = "NEW/NORMAL")
    private String tag;

    @Schema(description = "各维度得分与依据 JSON")
    private String detail;

    private LocalDateTime calculatedAt;

    private LocalDateTime createdAt;
}
