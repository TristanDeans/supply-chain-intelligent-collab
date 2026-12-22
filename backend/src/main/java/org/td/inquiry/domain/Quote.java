package org.td.inquiry.domain;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.td.basic.domain.BaseDomain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "报价单（多版本，只认最新一版）")
public class Quote extends BaseDomain {

    private Long inquiryId;

    private Long supplierId;

    private Integer version;

    private BigDecimal totalAmount;

    @Schema(description = "1 含税 0 不含")
    private Integer taxIncluded;

    private String currency;

    private Integer deliveryDays;

    private String paymentTerms;

    private LocalDate validUntil;

    @Schema(description = "1 含运费 0 不含")
    private Integer freightIncluded;

    private BigDecimal freightAmount;

    private BigDecimal moq;

    private BigDecimal supplyQty;

    private String remark;

    private String attachmentKey;

    @Schema(description = "LINK/MANUAL")
    private String source;

    private String submitIp;

    private String submitUa;

    @Schema(description = "1 最新 0 历史")
    private Integer isLatest;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
