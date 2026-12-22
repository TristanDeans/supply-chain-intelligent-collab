package org.td.inquiry.mq;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.td.basic.config.MqConfig;
import org.td.inquiry.domain.Inquiry;
import org.td.inquiry.domain.InquirySupplier;
import org.td.inquiry.mapper.InquiryMapper;
import org.td.inquiry.mapper.InquirySupplierMapper;
import org.td.inquiry.service.INotificationService;

import java.time.LocalDateTime;

/**
 * 询价发信消费者：真正的发信在 NotificationService，失败只更新发送状态并等待补偿任务重试。
 */
@Component
public class InquirySendListener {

    private static final Logger log = LoggerFactory.getLogger(InquirySendListener.class);

    @Autowired
    private InquiryMapper inquiryMapper;

    @Autowired
    private InquirySupplierMapper inquirySupplierMapper;

    @Autowired
    private INotificationService notificationService;

    @RabbitListener(queues = MqConfig.INQUIRY_SEND_QUEUE)
    public void onMessage(InquirySendMessage message) {
        handle(message);
    }

    public void handle(InquirySendMessage message) {
        Inquiry inquiry = inquiryMapper.loadById(message.getInquiryId());
        if (inquiry == null) {
            return;
        }
        if (!"CREATED".equals(inquiry.getStatus()) && !"SENT".equals(inquiry.getStatus())
                && !"PARTIAL".equals(inquiry.getStatus())) {
            log.info("询价已结束，跳过发信：inquiryId={}, status={}", inquiry.getId(), inquiry.getStatus());
            return;
        }
        InquirySupplier invite = inquirySupplierMapper
                .loadByInquiryAndSupplier(message.getInquiryId(), message.getSupplierId());
        if (invite == null) {
            return;
        }
        if ("SENT".equals(invite.getSendStatus())) {
            return;
        }
        try {
            notificationService.sendInquiryInvite(message.getInquiryId(), message.getSupplierId());
            inquirySupplierMapper.updateSendStatus(invite.getId(), "SENT", LocalDateTime.now(), null,
                    invite.getRetryCount() == null ? 0 : invite.getRetryCount());
            inquiryMapper.markSent(message.getInquiryId(), LocalDateTime.now());
        } catch (Exception e) {
            log.warn("询价发信失败：inquiryId={}, supplierId={}", message.getInquiryId(), message.getSupplierId(), e);
            int retry = (invite.getRetryCount() == null ? 0 : invite.getRetryCount()) + 1;
            inquirySupplierMapper.updateSendStatus(invite.getId(), "FAILED", null, truncate(e.getMessage()), retry);
        }
    }

    private String truncate(String value) {
        if (value == null) {
            return "发送失败";
        }
        return value.length() > 480 ? value.substring(0, 480) : value;
    }
}
