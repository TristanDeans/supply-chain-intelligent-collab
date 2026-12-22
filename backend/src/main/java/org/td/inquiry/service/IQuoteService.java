package org.td.inquiry.service;

import org.td.inquiry.domain.Quote;
import org.td.inquiry.dto.PublicQuoteVO;
import org.td.inquiry.dto.QuoteSubmitRequest;

public interface IQuoteService {

    /**
     * 公开报价页数据（只读询价 + 我的最新报价）。
     */
    PublicQuoteVO view(String token);

    /**
     * 供应商通过链接提交/改价（截止前可重复提交，保留版本）。
     */
    Quote submit(String token, QuoteSubmitRequest request, String ip, String userAgent);

    /**
     * 内部代录报价。
     */
    Quote saveManual(Long inquiryId, Long supplierId, QuoteSubmitRequest request);

    /**
     * 根据回价情况刷新询价状态（SENT / PARTIAL / READY）。
     */
    void refreshInquiryStatus(Long inquiryId);
}
