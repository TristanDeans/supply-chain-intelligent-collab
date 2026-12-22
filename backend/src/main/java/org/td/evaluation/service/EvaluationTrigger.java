package org.td.evaluation.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.td.evaluation.service.IEvaluationService;

/**
 * 询价侧事件 → 评估工作流恢复的触发器。
 * 必须在事务提交后再调 AI，避免长时间持有数据库连接与事务。
 */
@Component
public class EvaluationTrigger {

    @Autowired
    private IEvaluationService evaluationService;

    public void quotesReady(Long inquiryId) {
        trigger(inquiryId, "QUOTES_READY");
    }

    public void quotesTimeout(Long inquiryId) {
        trigger(inquiryId, "QUOTES_TIMEOUT");
    }

    private void trigger(Long inquiryId, String event) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    evaluationService.resumeByInquiry(inquiryId, event);
                }
            });
            return;
        }
        evaluationService.resumeByInquiry(inquiryId, event);
    }
}
