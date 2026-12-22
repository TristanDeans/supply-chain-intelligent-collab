package org.td.inquiry.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Data
@Schema(description = "报价提交入参")
public class QuoteSubmitRequest {

    private List<QuoteItemRequest> items;

    private Boolean taxIncluded;

    private Integer deliveryDays;

    private String paymentTerms;

    private LocalDate validUntil;

    private Boolean freightIncluded;

    private BigDecimal freightAmount;

    private BigDecimal moq;

    private BigDecimal supplyQty;

    private String remark;
}
