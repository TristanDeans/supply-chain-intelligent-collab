package org.td.order.service;

import org.td.basic.util.PageData;
import org.td.evaluation.domain.EvaluationResult;
import org.td.evaluation.domain.EvaluationRun;
import org.td.order.domain.PurchaseOrder;
import org.td.order.dto.OrderCreateRequest;
import org.td.order.dto.OrderDetailVO;
import org.td.order.dto.PublicOrderVO;
import org.td.order.query.OrderQuery;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public interface IOrderService {

    /**
     * 按评估推荐供应商生成采购订单草稿；同一评估重复调用返回已存在的订单（幂等）。
     */
    PurchaseOrder createDraftFromEvaluation(EvaluationRun run, EvaluationResult result);

    /**
     * 同上，但允许人工决策指定成交供应商（chosenSupplierId 为空时按推荐供应商）。
     */
    PurchaseOrder createDraftFromEvaluation(EvaluationRun run, EvaluationResult result, Long chosenSupplierId);

    PageData<PurchaseOrder> queryPage(OrderQuery query);

    OrderDetailVO detail(Long id);

    /**
     * 发送订单：校验供应商与资质，金额 ≥ 5 万或新供应商首单需二次确认。
     */
    void send(Long id);

    /**
     * 审批人二次确认后真正发送。
     */
    void approve(Long id);

    /**
     * 代录电话单（直接生效）或手工建单（草稿）。
     */
    Long createByOperator(OrderCreateRequest request);

    void close(Long id, String reason);

    /**
     * 超时后发给下一家候选，返回新订单 ID。
     */
    Long createFallback(Long id);

    PublicOrderVO publicView(String token);

    void accept(String token);

    void reject(String token, String reason);

    void reschedule(String token, LocalDate expectedDate, String reason);

    /**
     * 4 小时提醒 / 9 小时电话催办。
     */
    void remindScan();

    /**
     * 12 小时未确认：作废、失效链接、释放在途、生成替补建议。
     */
    void timeoutScan();

    List<Map<String, Object>> todos();
}
