package org.td.order.job;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.td.order.service.IOrderService;

/**
 * 订单确认倒计时：4 小时提醒、9 小时电话待办、12 小时超时作废并给替补建议。
 */
@Component
@ConditionalOnProperty(name = "td.business.scheduler-enabled", havingValue = "true", matchIfMissing = true)
public class OrderScheduledJob {

    private static final Logger log = LoggerFactory.getLogger(OrderScheduledJob.class);

    @Autowired
    private IOrderService orderService;

    @Scheduled(fixedDelayString = "${td.business.po-scan-ms:60000}", initialDelay = 30000)
    public void scan() {
        try {
            orderService.remindScan();
        } catch (Exception e) {
            log.warn("订单提醒扫描失败", e);
        }
        try {
            orderService.timeoutScan();
        } catch (Exception e) {
            log.warn("订单超时扫描失败", e);
        }
    }
}
