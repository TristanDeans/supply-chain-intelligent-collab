package org.td.evaluation.service;

import org.td.basic.util.PageData;
import org.td.evaluation.domain.EvaluationRun;
import org.td.evaluation.dto.AgentLogRequest;
import org.td.evaluation.dto.EvaluationDetailVO;
import org.td.evaluation.dto.EvaluationResultRequest;
import org.td.evaluation.dto.EvaluationStartRequest;
import org.td.evaluation.query.EvaluationQuery;

public interface IEvaluationService {

    PageData<EvaluationRun> queryPage(EvaluationQuery query);

    EvaluationDetailVO detail(Long runId);

    /**
     * 发起评估：创建运行记录并调 AI 起图，跑到等报价中断点返回。
     */
    Long start(EvaluationStartRequest request);

    /**
     * 人工确认：AI 收尾并生成结论，Java 按推荐供应商生成订单草稿。
     */
    void confirm(Long runId, String comment);

    /**
     * 人工确认（Agent 决策）：selectedSupplierId 非空表示采购员指定了推荐以外的成交供应商。
     */
    void confirm(Long runId, String comment, Long selectedSupplierId);

    /**
     * 人工驳回：回到找候选重跑，旧询价单作废。
     */
    void reject(Long runId, String comment);

    /**
     * 询价侧事件（报价到齐 / 超时）触发评估继续。
     */
    void resumeByInquiry(Long inquiryId, String event);

    void recordLog(Long runId, AgentLogRequest request);

    void saveResult(Long runId, EvaluationResultRequest request);

    /**
     * 按评估结论生成订单草稿（供 AI 收尾节点调用，幂等）。
     */
    org.td.order.domain.PurchaseOrder createPoDraft(Long runId);

    /**
     * 按评估结论生成订单草稿；supplierId 非空表示按人工指定的成交供应商生成。
     */
    org.td.order.domain.PurchaseOrder createPoDraft(Long runId, Long supplierId);

    EvaluationRun loadRun(Long runId);
}
