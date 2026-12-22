package org.td.supplier.domain;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.td.basic.domain.BaseDomain;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "供应商可供品类")
public class SupplierProduct extends BaseDomain {

    private Long supplierId;

    private Long categoryId;

    private String materialName;

    private String spec;

    @Schema(description = "工艺能力")
    private String craft;

    @Schema(description = "产能，如 50万件/月")
    private String capacity;

    @Schema(description = "最小起订量")
    private BigDecimal moq;

    private String unit;

    @Schema(description = "参考单价")
    private BigDecimal refPrice;

    @Schema(description = "供货周期（天）")
    private Integer leadTimeDays;

    private String status;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    private Integer deleted;
}
