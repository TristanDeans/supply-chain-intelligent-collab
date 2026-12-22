package org.td.order.domain;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.td.basic.domain.BaseDomain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "采购订单明细")
public class PoItem extends BaseDomain {

    private Long poId;

    private Integer lineNo;

    private Long demandItemId;

    private Long materialId;

    private String materialName;

    private String spec;

    private String unit;

    private BigDecimal quantity;

    private BigDecimal unitPrice;

    private BigDecimal lineTotal;

    private BigDecimal receivedQty;

    private BigDecimal qualifiedQty;

    private LocalDate expectedDate;

    @Schema(description = "OPEN/PARTIAL/CLOSED")
    private String status;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
