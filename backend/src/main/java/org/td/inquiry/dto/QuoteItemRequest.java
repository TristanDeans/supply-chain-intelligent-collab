package org.td.inquiry.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;

@Data
@Schema(description = "报价行")
public class QuoteItemRequest {

    private Long demandItemId;

    @Schema(description = "物料名称，不传时按 demandItemId 取需求行")
    private String materialName;

    private String spec;

    private BigDecimal unitPrice;

    private BigDecimal quantity;

    private BigDecimal availableQty;

    private Boolean inStock;

    private Integer deliveryDays;

    private String remark;
}
