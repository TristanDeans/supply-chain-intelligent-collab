package org.td.inventory.domain;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.td.basic.domain.BaseDomain;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "库存流水（库存只能通过流水改变）")
public class StockMovement extends BaseDomain {

    private Long materialId;

    private Long warehouseId;

    @Schema(description = "ON_HAND/IN_TRANSIT/PENDING")
    private String stockBucket;

    @Schema(description = "IN/OUT/ADJUST")
    private String bizType;

    @Schema(description = "PO_RECEIPT/PO_SEND/PO_EXPIRE/RETURN/ISSUE/SCRAP/COUNT")
    private String sourceType;

    private Long sourceId;

    private BigDecimal qtyChange;

    private BigDecimal balanceAfter;

    private Long operatorId;

    private String remark;

    private LocalDateTime createdAt;

    @Schema(description = "展示用：物料名称")
    private String materialName;
}
