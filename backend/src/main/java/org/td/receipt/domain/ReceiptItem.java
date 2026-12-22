package org.td.receipt.domain;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.td.basic.domain.BaseDomain;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "到货验收明细")
public class ReceiptItem extends BaseDomain {

    private Long receiptId;

    private Long poItemId;

    private BigDecimal receivedQty;

    private BigDecimal qualifiedQty;

    private BigDecimal unqualifiedQty;

    private String unqualifiedReason;

    private LocalDateTime createdAt;

    @Schema(description = "展示用：物料名称")
    private String materialName;

    @Schema(description = "展示用：规格")
    private String spec;

    @Schema(description = "展示用：单位")
    private String unit;

    @Schema(description = "展示用：订单订购数量")
    private BigDecimal orderedQty;

    @Schema(description = "展示用：订单已收数量")
    private BigDecimal poReceivedQty;
}
