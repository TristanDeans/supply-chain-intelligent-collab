package org.td.inquiry.service;

import org.td.basic.util.PageData;
import org.td.inquiry.domain.Inquiry;
import org.td.inquiry.dto.InquiryCreateRequest;
import org.td.inquiry.dto.InquiryDetailVO;
import org.td.inquiry.dto.ManualQuoteRequest;
import org.td.inquiry.query.InquiryQuery;

public interface IInquiryService {

    Long create(InquiryCreateRequest request);

    PageData<Inquiry> queryPage(InquiryQuery query);

    InquiryDetailVO detail(Long id);

    void resend(Long id, Long supplierId);

    void close(Long id);

    /**
     * 电话报价代录：直接落报价单（source=MANUAL），不需要 token。
     */
    Long manualQuote(Long id, ManualQuoteRequest request);

    /**
     * 截止时间扫描：过期询价置 TIMEOUT 并吊销链接。
     */
    void timeoutScan();

    /**
     * 发信失败补偿：重投最多 3 次。
     */
    void retryFailedSends();
}
