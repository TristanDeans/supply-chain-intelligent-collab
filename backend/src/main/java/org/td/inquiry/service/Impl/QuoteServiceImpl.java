package org.td.inquiry.service.Impl;

import cn.hutool.core.util.IdUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.td.auth.service.IAuditLogService;
import org.td.demand.domain.DemandItem;
import org.td.demand.mapper.DemandItemMapper;
import org.td.inquiry.domain.AccessToken;
import org.td.inquiry.domain.Inquiry;
import org.td.inquiry.domain.InquirySupplier;
import org.td.inquiry.domain.Quote;
import org.td.inquiry.domain.QuoteItem;
import org.td.inquiry.dto.PublicQuoteVO;
import org.td.inquiry.dto.QuoteItemRequest;
import org.td.inquiry.dto.QuoteSubmitRequest;
import org.td.inquiry.mapper.InquiryMapper;
import org.td.inquiry.mapper.InquirySupplierMapper;
import org.td.inquiry.mapper.QuoteItemMapper;
import org.td.inquiry.mapper.QuoteMapper;
import org.td.inquiry.service.IAccessTokenService;
import org.td.inquiry.service.IQuoteService;
import org.td.supplier.domain.Supplier;
import org.td.supplier.mapper.SupplierMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class QuoteServiceImpl implements IQuoteService {

    private static final List<String> CLOSED_STATUS = List.of("TIMEOUT", "CANCELLED", "EVALUATED", "APPROVED");

    @Autowired
    private InquiryMapper inquiryMapper;

    @Autowired
    private InquirySupplierMapper inquirySupplierMapper;

    @Autowired
    private QuoteMapper quoteMapper;

    @Autowired
    private QuoteItemMapper quoteItemMapper;

    @Autowired
    private DemandItemMapper demandItemMapper;

    @Autowired
    private SupplierMapper supplierMapper;

    @Autowired
    private IAccessTokenService accessTokenService;

    @Autowired
    private IAuditLogService auditLogService;

    @Autowired
    private org.td.evaluation.service.EvaluationTrigger evaluationTrigger;

    @Override
    public PublicQuoteVO view(String token) {
        AccessToken accessToken = accessTokenService.validateQuoteToken(token);
        Inquiry inquiry = inquiryMapper.loadById(accessToken.getInquiryId());
        if (inquiry == null) {
            throw new RuntimeException("询价单不存在");
        }
        Supplier supplier = supplierMapper.loadById(accessToken.getSupplierId());

        Quote latest = quoteMapper.loadLatestByInquiryAndSupplier(inquiry.getId(), accessToken.getSupplierId());
        List<QuoteItem> latestItems = latest == null ? new ArrayList<>()
                : quoteItemMapper.listByQuoteId(latest.getId());

        boolean expired = LocalDateTime.now().isAfter(inquiry.getDeadline());
        boolean closed = inquiry.getClosedAt() != null || CLOSED_STATUS.contains(inquiry.getStatus());

        PublicQuoteVO vo = new PublicQuoteVO();
        vo.setInquiryNo(inquiry.getInquiryNo());
        vo.setInquiryStatus(inquiry.getStatus());
        vo.setDeadline(inquiry.getDeadline());
        vo.setExpired(expired);
        vo.setCanEdit(!expired && !closed);
        vo.setSupplierName(supplier == null ? null : supplier.getName());
        vo.setItems(demandItemMapper.listByDemandId(inquiry.getDemandId()));
        vo.setMyQuote(latest);
        vo.setMyQuoteItems(latestItems);
        vo.setSubmitCount(latest == null ? 0 : latest.getVersion());
        accessTokenService.touchVisit(accessToken.getId());
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Quote submit(String token, QuoteSubmitRequest request, String ip, String userAgent) {
        AccessToken accessToken = accessTokenService.validateQuoteToken(token);
        Inquiry inquiry = inquiryMapper.loadById(accessToken.getInquiryId());
        if (inquiry == null) {
            throw new RuntimeException("询价单不存在");
        }
        if (inquiry.getClosedAt() != null || "CANCELLED".equals(inquiry.getStatus())
                || "TIMEOUT".equals(inquiry.getStatus())) {
            throw new RuntimeException("询价已关闭，不能再报价");
        }
        if (LocalDateTime.now().isAfter(inquiry.getDeadline())) {
            throw new RuntimeException("已过报价截止时间，不能再提交或改价");
        }
        return doSave(inquiry, accessToken.getSupplierId(), request, "LINK", accessToken, ip, userAgent);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Quote saveManual(Long inquiryId, Long supplierId, QuoteSubmitRequest request) {
        Inquiry inquiry = inquiryMapper.loadById(inquiryId);
        if (inquiry == null) {
            throw new RuntimeException("询价单不存在");
        }
        if (CLOSED_STATUS.contains(inquiry.getStatus()) || inquiry.getClosedAt() != null) {
            throw new RuntimeException("询价已结束，不能代录报价");
        }
        if (inquirySupplierMapper.loadByInquiryAndSupplier(inquiryId, supplierId) == null) {
            throw new RuntimeException("该供应商不在本次询价范围内");
        }
        return doSave(inquiry, supplierId, request, "MANUAL", null, null, null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void refreshInquiryStatus(Long inquiryId) {
        Inquiry inquiry = inquiryMapper.loadById(inquiryId);
        if (inquiry == null || CLOSED_STATUS.contains(inquiry.getStatus())) {
            return;
        }
        List<InquirySupplier> invites = inquirySupplierMapper.listByInquiryId(inquiryId);
        if (invites.isEmpty()) {
            return;
        }
        int total = invites.size();
        long responded = invites.stream().filter(item -> item.getRespondedAt() != null).count();
        String next;
        if (responded == 0) {
            next = "CREATED".equals(inquiry.getStatus()) ? "CREATED" : "SENT";
        } else if (responded >= total) {
            next = "READY";
        } else {
            next = "PARTIAL";
        }
        if (!next.equals(inquiry.getStatus())) {
            inquiryMapper.updateStatus(inquiryId, next, null);
        }
    }

    private Quote doSave(Inquiry inquiry, Long supplierId, QuoteSubmitRequest request, String source,
                         AccessToken accessToken, String ip, String userAgent) {
        if (request == null || request.getItems() == null || request.getItems().isEmpty()) {
            throw new IllegalArgumentException("请至少填写一行报价");
        }
        List<DemandItem> demandItems = demandItemMapper.listByDemandId(inquiry.getDemandId());
        Map<Long, DemandItem> demandItemIndex = new LinkedHashMap<>();
        for (DemandItem demandItem : demandItems) {
            demandItemIndex.put(demandItem.getId(), demandItem);
        }

        BigDecimal total = BigDecimal.ZERO;
        List<QuoteItem> rows = new ArrayList<>();
        int lineNo = 1;
        for (QuoteItemRequest item : request.getItems()) {
            DemandItem demandItem = item.getDemandItemId() == null ? null : demandItemIndex.get(item.getDemandItemId());
            if (item.getDemandItemId() != null && demandItem == null) {
                throw new IllegalArgumentException("第 " + lineNo + " 行与需求明细不匹配");
            }
            String materialName = demandItem != null ? demandItem.getMaterialName() : item.getMaterialName();
            if (materialName == null || materialName.isBlank()) {
                throw new IllegalArgumentException("第 " + lineNo + " 行物料名称必填");
            }
            if (item.getUnitPrice() == null || item.getUnitPrice().signum() <= 0) {
                throw new IllegalArgumentException("第 " + lineNo + " 行单价必须大于 0");
            }
            BigDecimal quantity = item.getQuantity() != null ? item.getQuantity()
                    : (demandItem == null ? null : demandItem.getQuantity());
            if (quantity == null || quantity.signum() <= 0) {
                throw new IllegalArgumentException("第 " + lineNo + " 行数量必须大于 0");
            }
            BigDecimal lineTotal = item.getUnitPrice().multiply(quantity).setScale(4, RoundingMode.HALF_UP);
            total = total.add(lineTotal);

            QuoteItem quoteItem = new QuoteItem();
            quoteItem.setId(IdUtil.getSnowflakeNextId());
            quoteItem.setDemandItemId(item.getDemandItemId());
            quoteItem.setMaterialName(materialName);
            quoteItem.setSpec(item.getSpec() != null ? item.getSpec() : (demandItem == null ? null : demandItem.getSpec()));
            quoteItem.setUnitPrice(item.getUnitPrice());
            quoteItem.setQuantity(quantity);
            quoteItem.setLineTotal(lineTotal);
            quoteItem.setAvailableQty(item.getAvailableQty());
            quoteItem.setInStock(Boolean.FALSE.equals(item.getInStock()) ? 0 : 1);
            quoteItem.setDeliveryDays(item.getDeliveryDays());
            quoteItem.setRemark(item.getRemark());
            rows.add(quoteItem);
            lineNo++;
        }

        boolean freightIncluded = request.getFreightIncluded() == null || request.getFreightIncluded();
        if (!freightIncluded && request.getFreightAmount() != null) {
            total = total.add(request.getFreightAmount());
        }

        int version = quoteMapper.nextVersion(inquiry.getId(), supplierId);
        quoteMapper.markPreviousNotLatest(inquiry.getId(), supplierId);

        Quote quote = new Quote();
        quote.setId(IdUtil.getSnowflakeNextId());
        quote.setInquiryId(inquiry.getId());
        quote.setSupplierId(supplierId);
        quote.setVersion(version);
        quote.setTotalAmount(total.setScale(4, RoundingMode.HALF_UP));
        quote.setTaxIncluded(Boolean.FALSE.equals(request.getTaxIncluded()) ? 0 : 1);
        quote.setCurrency("CNY");
        quote.setDeliveryDays(request.getDeliveryDays());
        quote.setPaymentTerms(request.getPaymentTerms());
        quote.setValidUntil(request.getValidUntil());
        quote.setFreightIncluded(freightIncluded ? 1 : 0);
        quote.setFreightAmount(request.getFreightAmount());
        quote.setMoq(request.getMoq());
        quote.setSupplyQty(request.getSupplyQty());
        quote.setRemark(request.getRemark());
        quote.setSource(source);
        quote.setSubmitIp(ip);
        quote.setSubmitUa(userAgent == null ? null : truncate(userAgent));
        quote.setIsLatest(1);
        quoteMapper.save(quote);

        for (QuoteItem row : rows) {
            row.setQuoteId(quote.getId());
            quoteItemMapper.save(row);
        }

        InquirySupplier invite = inquirySupplierMapper.loadByInquiryAndSupplier(inquiry.getId(), supplierId);
        if (invite != null) {
            inquirySupplierMapper.markResponded(invite.getId(), LocalDateTime.now());
        }
        if (accessToken != null) {
            accessTokenService.touchSubmit(accessToken.getId());
        }

        Map<String, Object> trace = new LinkedHashMap<>();
        trace.put("inquiryNo", inquiry.getInquiryNo());
        trace.put("supplierId", supplierId);
        trace.put("version", version);
        trace.put("totalAmount", quote.getTotalAmount());
        trace.put("source", source);
        auditLogService.record("QUOTE_SUBMIT", "inquiry", inquiry.getId(), trace);

        refreshInquiryStatus(inquiry.getId());
        Inquiry refreshed = inquiryMapper.loadById(inquiry.getId());
        if (refreshed != null && "READY".equals(refreshed.getStatus())) {
            // 报价凑齐：事务提交后让 AI 评估继续比价
            evaluationTrigger.quotesReady(inquiry.getId());
        }
        return quote;
    }

    private String truncate(String value) {
        return value.length() > 250 ? value.substring(0, 250) : value;
    }
}
