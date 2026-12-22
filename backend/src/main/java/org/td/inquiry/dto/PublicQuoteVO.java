package org.td.inquiry.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.td.demand.domain.DemandItem;
import org.td.inquiry.domain.Quote;
import org.td.inquiry.domain.QuoteItem;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Schema(description = "报价页（免登录）视图")
public class PublicQuoteVO {

    private String inquiryNo;

    private String inquiryStatus;

    private LocalDateTime deadline;

    @Schema(description = "是否已过截止时间（只读）")
    private Boolean expired;

    @Schema(description = "当前是否可提交/改价")
    private Boolean canEdit;

    private String supplierName;

    private List<DemandItem> items;

    private Quote myQuote;

    private List<QuoteItem> myQuoteItems;

    @Schema(description = "已提交次数（版本）")
    private Integer submitCount;
}
