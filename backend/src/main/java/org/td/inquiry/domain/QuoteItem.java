package org.td.inquiry.domain;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.td.basic.domain.BaseDomain;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "报价明细")
public class QuoteItem extends BaseDomain {

    private Long quoteId;

    private Long demandItemId;

    private String materialName;

    private String spec;

    private BigDecimal unitPrice;

    private BigDecimal quantity;

    private BigDecimal lineTotal;

    private BigDecimal availableQty;

    @Schema(description = "1 现货 0 非现货")
    private Integer inStock;

    private Integer deliveryDays;

    private String remark;

    private LocalDateTime createdAt;
}
