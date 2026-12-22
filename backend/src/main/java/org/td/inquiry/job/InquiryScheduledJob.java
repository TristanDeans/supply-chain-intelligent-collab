package org.td.inquiry.job;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.td.inquiry.service.IInquiryService;

/**
 * 询价相关定时任务：截止超时关闭 + 发信失败补偿（最多重试 3 次）。
 */
@Component
@ConditionalOnProperty(name = "td.business.scheduler-enabled", havingValue = "true", matchIfMissing = true)
public class InquiryScheduledJob {

    private static final Logger log = LoggerFactory.getLogger(InquiryScheduledJob.class);

    @Autowired
    private IInquiryService inquiryService;

    @Scheduled(fixedDelayString = "${td.business.inquiry-timeout-ms:60000}", initialDelay = 20000)
    public void timeoutScan() {
        try {
            inquiryService.timeoutScan();
        } catch (Exception e) {
            log.warn("询价超时扫描失败", e);
        }
    }

    @Scheduled(fixedDelayString = "${td.business.inquiry-retry-ms:120000}", initialDelay = 60000)
    public void retryFailedSends() {
        try {
            inquiryService.retryFailedSends();
        } catch (Exception e) {
            log.warn("询价发信补偿失败", e);
        }
    }
}
