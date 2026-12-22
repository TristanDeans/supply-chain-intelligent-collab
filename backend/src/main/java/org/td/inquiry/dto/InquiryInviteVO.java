package org.td.inquiry.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.td.inquiry.domain.QuoteItem;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Schema(description = "询价邀请供应商视图")
public class InquiryInviteVO {

    private Long id;

    private Long supplierId;

    private String supplierName;

    @Schema(description = "供应商联系邮箱（发询价邮件用）")
    private String supplierEmail;

    private String sendStatus;

    private LocalDateTime sentAt;

    private Integer retryCount;

    private String lastError;

    private LocalDateTime respondedAt;

    private Long quoteId;

    private BigDecimal quoteTotal;

    private Integer quoteVersion;

    private List<QuoteItem> quoteItems;

    @Schema(description = "报价页链接（72 小时有效）")
    private String quoteUrl;
}
