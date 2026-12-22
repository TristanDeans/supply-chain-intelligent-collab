package org.td.inquiry.mq;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.td.basic.config.MqConfig;

/**
 * 询价发信生产者：事务内调用时等提交后再发，避免消费者读不到未提交的询价数据。
 */
@Component
public class InquirySendProducer {

    private static final Logger log = LoggerFactory.getLogger(InquirySendProducer.class);

    @Autowired
    private RabbitTemplate rabbitTemplate;

    public void send(Long inquiryId, Long supplierId) {
        InquirySendMessage message = new InquirySendMessage(inquiryId, supplierId);
        Runnable task = () -> {
            try {
                rabbitTemplate.convertAndSend(MqConfig.INQUIRY_SEND_QUEUE, message);
            } catch (Exception e) {
                log.error("投递询价发信消息失败：inquiryId={}, supplierId={}", inquiryId, supplierId, e);
            }
        };
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    task.run();
                }
            });
        } else {
            task.run();
        }
    }

    public void send(InquirySendMessage message) {
        send(message.getInquiryId(), message.getSupplierId());
    }
}
