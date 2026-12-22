package org.td.evaluation.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.td.inquiry.domain.QuoteItem;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Data
@Schema(description = "内部接口返回的报价（每家最新一版）")
public class InternalQuoteVO {

    private Long supplierId;

    private String supplierName;

    private Long quoteId;

    private Integer version;

    private BigDecimal totalAmount;

    private Integer taxIncluded;

    private Integer deliveryDays;

    private String paymentTerms;

    private LocalDate validUntil;

    private Integer freightIncluded;

    private BigDecimal freightAmount;

    private BigDecimal moq;

    private BigDecimal supplyQty;

    private String remark;

    private String source;

    private List<QuoteItem> items = new ArrayList<>();
}
