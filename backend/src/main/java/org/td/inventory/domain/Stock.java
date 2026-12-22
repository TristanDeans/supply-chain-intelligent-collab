package org.td.inventory.domain;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.td.basic.domain.BaseDomain;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "库存结存（在库/在途/待检三口径）")
public class Stock extends BaseDomain {

    private Long materialId;

    private Long warehouseId;

    private BigDecimal onHand;

    private BigDecimal inTransit;

    private BigDecimal pending;

    private LocalDateTime updatedAt;

    @Schema(description = "展示用：物料名称")
    private String materialName;

    @Schema(description = "展示用：仓库名称")
    private String warehouseName;
}
