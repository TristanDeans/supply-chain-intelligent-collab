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
import org.td.auth.annotation.InternalOnly;
import org.td.catalog.domain.Material;
import org.td.catalog.mapper.CategoryMapper;
import org.td.catalog.mapper.MaterialMapper;
import org.td.demand.domain.DemandItem;
import org.td.demand.domain.ProcurementDemand;
import org.td.demand.mapper.DemandItemMapper;
import org.td.demand.mapper.ProcurementDemandMapper;
import org.td.evaluation.dto.AgentLogRequest;
import org.td.evaluation.dto.EvaluationResultRequest;
import org.td.evaluation.dto.InternalQuoteVO;
import org.td.evaluation.service.IEvaluationService;
import org.td.inquiry.domain.Inquiry;
import org.td.inquiry.domain.InquirySupplier;
import org.td.inquiry.domain.Quote;
import org.td.inquiry.dto.InquiryCreateRequest;
import org.td.inquiry.mapper.InquiryMapper;
import org.td.inquiry.mapper.InquirySupplierMapper;
import org.td.inquiry.mapper.QuoteItemMapper;
import org.td.inquiry.mapper.QuoteMapper;
import org.td.inquiry.service.IInquiryService;
import org.td.order.domain.PurchaseOrder;
import org.td.supplier.domain.Supplier;
import org.td.supplier.mapper.SupplierMapper;
import org.td.util.AjaxResult;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 给 AI 服务用的内部工具接口：只校验 X-Internal-Key。
 * AI 不连 MySQL，需求、询价、报价、评估结果的读写都走这里。
 */
@Tag(name = "内部-AI 工具接口")
@RestController
@RequestMapping("/internal")
@InternalOnly
public class InternalToolController {

    @Autowired
    private ProcurementDemandMapper demandMapper;

    @Autowired
    private DemandItemMapper demandItemMapper;

    @Autowired
    private MaterialMapper materialMapper;

    @Autowired
    private CategoryMapper categoryMapper;

    @Autowired
    private IInquiryService inquiryService;

    @Autowired
    private InquiryMapper inquiryMapper;

    @Autowired
    private InquirySupplierMapper inquirySupplierMapper;

    @Autowired
    private QuoteMapper quoteMapper;

    @Autowired
    private QuoteItemMapper quoteItemMapper;

    @Autowired
    private SupplierMapper supplierMapper;

    @Autowired
    private IEvaluationService evaluationService;

    @Operation(summary = "需求详情（含明细与品类编码）")
    @GetMapping("/demands/{id}")
    public AjaxResult<ProcurementDemand> demand(@PathVariable Long id) {
        try {
            ProcurementDemand demand = demandMapper.loadById(id);
            if (demand == null) {
                return AjaxResult.error("需求不存在");
            }
            List<DemandItem> items = demandItemMapper.listByDemandId(id);
            for (DemandItem item : items) {
                if (item.getMaterialId() != null) {
                    Material material = materialMapper.loadById(item.getMaterialId());
                    if (material != null && material.getCategoryId() != null) {
                        item.setCategoryCode(categoryCode(material.getCategoryId()));
                    }
                }
            }
            demand.setItems(items);
            return AjaxResult.success(demand);
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage());
        }
    }

    @Operation(summary = "创建询价并触发发信")
    @PostMapping("/inquiries")
    public AjaxResult<Map<String, Object>> createInquiry(@RequestBody InquiryCreateRequest request) {
        try {
            Long inquiryId = inquiryService.create(request);
            Inquiry inquiry = inquiryMapper.loadById(inquiryId);
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("inquiryId", inquiryId);
            data.put("inquiryNo", inquiry == null ? null : inquiry.getInquiryNo());
            data.put("deadline", inquiry == null ? null : inquiry.getDeadline().toString());
            return AjaxResult.success(data);
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage() == null ? "创建询价失败" : e.getMessage());
        }
    }

    @Operation(summary = "询价单每家供应商最新一版报价")
    @GetMapping("/inquiries/{id}/quotes")
    public AjaxResult<List<InternalQuoteVO>> quotes(@PathVariable Long id) {
        try {
            List<InternalQuoteVO> result = new ArrayList<>();
            for (InquirySupplier invite : inquirySupplierMapper.listByInquiryId(id)) {
                Quote quote = quoteMapper.loadLatestByInquiryAndSupplier(id, invite.getSupplierId());
                if (quote == null) {
                    continue;
                }
                Supplier supplier = supplierMapper.loadById(invite.getSupplierId());
                InternalQuoteVO vo = new InternalQuoteVO();
                vo.setSupplierId(invite.getSupplierId());
                vo.setSupplierName(supplier == null ? null : supplier.getName());
                vo.setQuoteId(quote.getId());
                vo.setVersion(quote.getVersion());
                vo.setTotalAmount(quote.getTotalAmount());
                vo.setTaxIncluded(quote.getTaxIncluded());
                vo.setDeliveryDays(quote.getDeliveryDays());
                vo.setPaymentTerms(quote.getPaymentTerms());
                vo.setValidUntil(quote.getValidUntil());
                vo.setFreightIncluded(quote.getFreightIncluded());
                vo.setFreightAmount(quote.getFreightAmount());
                vo.setMoq(quote.getMoq());
                vo.setSupplyQty(quote.getSupplyQty());
                vo.setRemark(quote.getRemark());
                vo.setSource(quote.getSource());
                vo.setItems(quoteItemMapper.listByQuoteId(quote.getId()));
                result.add(vo);
            }
            return AjaxResult.success(result);
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage());
        }
    }

    @Operation(summary = "回写 AI 节点执行日志")
    @PostMapping("/evaluations/{runId}/logs")
    public AjaxResult<Void> recordLog(@PathVariable Long runId, @RequestBody AgentLogRequest request) {
        try {
            evaluationService.recordLog(runId, request);
            return AjaxResult.success();
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage());
        }
    }

    @Operation(summary = "回写评分明细与比选结论")
    @PostMapping("/evaluations/{runId}/result")
    public AjaxResult<Void> saveResult(@PathVariable Long runId, @RequestBody EvaluationResultRequest request) {
        try {
            evaluationService.saveResult(runId, request);
            return AjaxResult.success();
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage() == null ? "回写评估结论失败" : e.getMessage());
        }
    }

    @Operation(summary = "按评估结论生成订单草稿（幂等；可选 supplierId 指定成交供应商）")
    @PostMapping("/evaluations/{runId}/po-draft")
    public AjaxResult<Map<String, Object>> poDraft(@PathVariable Long runId,
                                                   @RequestBody(required = false) Map<String, Object> body) {
        try {
            Long supplierId = null;
            if (body != null && body.get("supplierId") != null) {
                supplierId = Long.valueOf(String.valueOf(body.get("supplierId")));
            }
            PurchaseOrder order = evaluationService.createPoDraft(runId, supplierId);
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("poId", order.getId());
            data.put("poNo", order.getPoNo());
            data.put("totalAmount", order.getTotalAmount());
            data.put("status", order.getStatus());
            return AjaxResult.success(data);
        } catch (Exception e) {
            return AjaxResult.error(e.getMessage() == null ? "生成订单草稿失败" : e.getMessage());
        }
    }

    private String categoryCode(Long categoryId) {
        var category = categoryMapper.loadById(categoryId);
        return category == null ? null : category.getCode();
    }
}
