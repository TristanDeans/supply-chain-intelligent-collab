package org.td.evaluation.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.td.auth.annotation.RequiresPerm;
import org.td.basic.util.PageData;
import org.td.evaluation.domain.EvaluationRun;
import org.td.evaluation.dto.EvaluationDecisionRequest;
import org.td.evaluation.dto.EvaluationDetailVO;
import org.td.evaluation.dto.EvaluationStartRequest;
import org.td.evaluation.query.EvaluationQuery;
import org.td.evaluation.service.IEvaluationService;
import org.td.util.AjaxResult;

@Tag(name = "AI 评估与人工确认")
@RestController
@RequestMapping("/api/evaluations")
public class EvaluationController {

    @Autowired
    private IEvaluationService evaluationService;

    @Operation(summary = "评估运行分页")
    @RequiresPerm("evaluation:run")
    @GetMapping("/page")
    public AjaxResult<PageData<EvaluationRun>> page(EvaluationQuery query) {
        try {
            return AjaxResult.success(evaluationService.queryPage(query));
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage());
        }
    }

    @Operation(summary = "评估详情：评分表 + 报告 + 节点日志 + 订单草稿")
    @RequiresPerm("evaluation:run")
    @GetMapping("/{runId}")
    public AjaxResult<EvaluationDetailVO> detail(@PathVariable Long runId) {
        try {
            return AjaxResult.success(evaluationService.detail(runId));
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage());
        }
    }

    @Operation(summary = "发起评估（跑到等报价中断点）")
    @RequiresPerm("evaluation:run")
    @PostMapping("/run")
    public AjaxResult<Long> run(@RequestBody EvaluationStartRequest request) {
        try {
            return AjaxResult.success(evaluationService.start(request));
        } catch (IllegalArgumentException e) {
            return AjaxResult.error(e.getMessage());
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage() == null ? "发起评估失败" : e.getMessage());
        }
    }

    @Operation(summary = "人工确认，生成采购订单草稿")
    @RequiresPerm("evaluation:confirm")
    @PostMapping("/{runId}/confirm")
    public AjaxResult<Void> confirm(@PathVariable Long runId,
                                    @RequestBody(required = false) EvaluationDecisionRequest request) {
        try {
            evaluationService.confirm(runId, request == null ? null : request.getComment());
            return AjaxResult.success();
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage() == null ? "确认失败" : e.getMessage());
        }
    }

    @Operation(summary = "人工驳回，回到找候选重跑")
    @RequiresPerm("evaluation:confirm")
    @PostMapping("/{runId}/reject")
    public AjaxResult<Void> reject(@PathVariable Long runId,
                                   @RequestBody(required = false) EvaluationDecisionRequest request) {
        try {
            evaluationService.reject(runId, request == null ? null : request.getComment());
            return AjaxResult.success();
        } catch (IllegalArgumentException e) {
            return AjaxResult.error(e.getMessage());
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage() == null ? "驳回失败" : e.getMessage());
        }
    }
}
