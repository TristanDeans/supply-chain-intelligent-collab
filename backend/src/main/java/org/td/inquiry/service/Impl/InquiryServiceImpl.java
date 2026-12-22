package org.td.inquiry.service.Impl;

import cn.hutool.core.util.IdUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.td.auth.service.IAuditLogService;
import org.td.basic.util.PageData;
import org.td.demand.domain.ProcurementDemand;
import org.td.demand.mapper.DemandItemMapper;
import org.td.demand.mapper.ProcurementDemandMapper;
import org.td.inquiry.domain.Inquiry;
import org.td.inquiry.domain.InquirySupplier;
import org.td.inquiry.domain.Quote;
import org.td.inquiry.dto.InquiryCreateRequest;
import org.td.inquiry.dto.InquiryDetailVO;
import org.td.inquiry.dto.InquiryInviteVO;
import org.td.inquiry.dto.ManualQuoteRequest;
import org.td.inquiry.mapper.InquiryMapper;
import org.td.inquiry.mapper.InquirySupplierMapper;
import org.td.inquiry.mapper.QuoteItemMapper;
import org.td.inquiry.mapper.QuoteMapper;
import org.td.inquiry.mq.InquirySendProducer;
import org.td.inquiry.query.InquiryQuery;
import org.td.inquiry.service.IAccessTokenService;
import org.td.inquiry.service.IInquiryService;
import org.td.inquiry.service.IQuoteService;
import org.td.supplier.domain.Supplier;
import org.td.supplier.mapper.SupplierMapper;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class InquiryServiceImpl implements IInquiryService {

    private static final Logger log = LoggerFactory.getLogger(InquiryServiceImpl.class);
    private static final Set<String> FINISHED_STATUS = Set.of("TIMEOUT", "CANCELLED", "EVALUATED", "APPROVED");

    @Autowired
    private InquiryMapper inquiryMapper;

    @Autowired
    private InquirySupplierMapper inquirySupplierMapper;

    @Autowired
    private ProcurementDemandMapper demandMapper;

    @Autowired
    private DemandItemMapper demandItemMapper;

    @Autowired
    private SupplierMapper supplierMapper;

    @Autowired
    private QuoteMapper quoteMapper;

    @Autowired
    private QuoteItemMapper quoteItemMapper;

    @Autowired
    private IAccessTokenService accessTokenService;

    @Autowired
    private IQuoteService quoteService;

    @Autowired
    private InquirySendProducer sendProducer;

    @Autowired
    private IAuditLogService auditLogService;

    @Autowired
    private org.td.evaluation.service.EvaluationTrigger evaluationTrigger;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(InquiryCreateRequest request) {
        if (request == null || request.getDemandId() == null) {
            throw new IllegalArgumentException("需求不能为空");
        }
        ProcurementDemand demand = demandMapper.loadById(request.getDemandId());
        if (demand == null) {
            throw new RuntimeException("需求不存在");
        }
        if (!"PARSED".equals(demand.getStatus()) && !"INQUIRING".equals(demand.getStatus())
                && !"EVALUATED".equals(demand.getStatus())) {
            throw new RuntimeException("需求需先完成 AI 解析或明细确认才能发起询价");
        }
        if (request.getSupplierIds() == null || request.getSupplierIds().isEmpty()) {
            throw new IllegalArgumentException("至少选择一家供应商");
        }
        Set<Long> supplierIds = new LinkedHashSet<>(request.getSupplierIds());
        int hours = request.getDeadlineHours() == null ? 72 : Math.max(1, request.getDeadlineHours());

        Inquiry inquiry = new Inquiry();
        inquiry.setId(IdUtil.getSnowflakeNextId());
        inquiry.setInquiryNo(nextInquiryNo());
        inquiry.setDemandId(demand.getId());
        inquiry.setStatus("CREATED");
        inquiry.setDeadline(LocalDateTime.now().plusHours(hours));
        inquiryMapper.save(inquiry);

        List<Supplier> suppliers = new ArrayList<>();
        for (Long supplierId : supplierIds) {
            Supplier supplier = supplierMapper.loadById(supplierId);
            if (supplier == null || !"ACTIVE".equals(supplier.getStatus())) {
                throw new RuntimeException("供应商不可用（未启用或不存在）：" + supplierId);
            }
            suppliers.add(supplier);

            InquirySupplier invite = new InquirySupplier();
            invite.setId(IdUtil.getSnowflakeNextId());
            invite.setInquiryId(inquiry.getId());
            invite.setSupplierId(supplierId);
            invite.setSendStatus("PENDING");
            invite.setRetryCount(0);
            inquirySupplierMapper.save(invite);

            // 先签发报价链接，邮件里才能带上
            accessTokenService.ensureQuoteToken(inquiry.getId(), supplierId);
        }

        demandMapper.updateStatus(demand.getId(), "INQUIRING");

        Map<String, Object> trace = new LinkedHashMap<>();
        trace.put("inquiryNo", inquiry.getInquiryNo());
        trace.put("demandNo", demand.getDemandNo());
        trace.put("supplierCount", suppliers.size());
        trace.put("deadline", inquiry.getDeadline().toString());
        auditLogService.record("INQUIRY_CREATE", "inquiry", inquiry.getId(), trace);

        for (Supplier supplier : suppliers) {
            sendProducer.send(inquiry.getId(), supplier.getId());
        }
        return inquiry.getId();
    }

    @Override
    public PageData<Inquiry> queryPage(InquiryQuery query) {
        Integer total = inquiryMapper.queryCount(query);
        if (total == null || total == 0) {
            return new PageData<>();
        }
        return new PageData<>(total, inquiryMapper.queryData(query));
    }

    @Override
    public InquiryDetailVO detail(Long id) {
        Inquiry inquiry = inquiryMapper.loadById(id);
        if (inquiry == null) {
            throw new RuntimeException("询价单不存在");
        }
        ProcurementDemand demand = demandMapper.loadById(inquiry.getDemandId());

        List<InquiryInviteVO> invites = new ArrayList<>();
        List<InquirySupplier> rows = inquirySupplierMapper.listByInquiryId(id);
        int responded = 0;
        for (InquirySupplier row : rows) {
            Supplier supplier = supplierMapper.loadById(row.getSupplierId());
            Quote latest = quoteMapper.loadLatestByInquiryAndSupplier(id, row.getSupplierId());

            InquiryInviteVO vo = new InquiryInviteVO();
            vo.setId(row.getId());
            vo.setSupplierId(row.getSupplierId());
            vo.setSupplierName(supplier == null ? null : supplier.getName());
            vo.setSupplierEmail(supplier == null ? null : supplier.getContactEmail());
            vo.setSendStatus(row.getSendStatus());
            vo.setSentAt(row.getSentAt());
            vo.setRetryCount(row.getRetryCount());
            vo.setLastError(row.getLastError());
            vo.setRespondedAt(row.getRespondedAt());
            if (latest != null) {
                vo.setQuoteId(latest.getId());
                vo.setQuoteTotal(latest.getTotalAmount());
                vo.setQuoteVersion(latest.getVersion());
                vo.setQuoteItems(quoteItemMapper.listByQuoteId(latest.getId()));
            }
            vo.setQuoteUrl(accessTokenService.cachedQuoteUrl(id, row.getSupplierId()));
            invites.add(vo);
            if (row.getRespondedAt() != null) {
                responded++;
            }
        }

        InquiryDetailVO vo = new InquiryDetailVO();
        vo.setInquiry(inquiry);
        vo.setDemandNo(demand == null ? null : demand.getDemandNo());
        vo.setDemandTitle(demand == null ? null : demand.getTitle());
        vo.setItems(demandItemMapper.listByDemandId(inquiry.getDemandId()));
        vo.setSuppliers(invites);
        vo.setTotalCount(invites.size());
        vo.setRespondedCount(responded);
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void resend(Long id, Long supplierId) {
        Inquiry inquiry = loadInquiry(id);
        if (FINISHED_STATUS.contains(inquiry.getStatus()) || inquiry.getClosedAt() != null) {
            throw new RuntimeException("询价已结束，不能重发");
        }
        InquirySupplier invite = inquirySupplierMapper.loadByInquiryAndSupplier(id, supplierId);
        if (invite == null) {
            throw new RuntimeException("该供应商不在本次询价范围内");
        }
        inquirySupplierMapper.updateSendStatus(invite.getId(), "PENDING", null, null,
                invite.getRetryCount() == null ? 0 : invite.getRetryCount());
        sendProducer.send(id, supplierId);
        auditLogService.record("INQUIRY_RESEND", "inquiry", id, Map.of("supplierId", supplierId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void close(Long id) {
        Inquiry inquiry = loadInquiry(id);
        if (FINISHED_STATUS.contains(inquiry.getStatus())) {
            throw new RuntimeException("询价已结束");
        }
        inquiryMapper.updateStatus(id, "CANCELLED", LocalDateTime.now());
        accessTokenService.revokeByInquiry(id);
        auditLogService.record("INQUIRY_CLOSE", "inquiry", id, null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long manualQuote(Long id, ManualQuoteRequest request) {
        Inquiry inquiry = loadInquiry(id);
        if (request == null || request.getSupplierId() == null) {
            throw new IllegalArgumentException("请选择供应商");
        }
        if (FINISHED_STATUS.contains(inquiry.getStatus()) || inquiry.getClosedAt() != null) {
            throw new RuntimeException("询价已结束，不能代录报价");
        }
        quoteService.saveManual(id, request.getSupplierId(), request.getQuote());
        auditLogService.record("QUOTE_MANUAL", "inquiry", id, Map.of("supplierId", request.getSupplierId()));
        return id;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void timeoutScan() {
        List<Inquiry> due = inquiryMapper.loadTimeoutable(LocalDateTime.now());
        for (Inquiry inquiry : due) {
            inquiryMapper.updateStatus(inquiry.getId(), "TIMEOUT", LocalDateTime.now());
            accessTokenService.revokeByInquiry(inquiry.getId());
            auditLogService.record("INQUIRY_TIMEOUT", "inquiry", inquiry.getId(),
                    Map.of("deadline", inquiry.getDeadline().toString()));
            // 截止超时：让 AI 用已收到的报价继续比价
            evaluationTrigger.quotesTimeout(inquiry.getId());
            log.info("询价超时自动关闭：{}", inquiry.getInquiryNo());
        }
    }

    @Override
    public void retryFailedSends() {
        List<InquirySupplier> retryable = inquirySupplierMapper.listRetryable(20);
        for (InquirySupplier invite : retryable) {
            sendProducer.send(invite.getInquiryId(), invite.getSupplierId());
        }
    }

    private Inquiry loadInquiry(Long id) {
        Inquiry inquiry = inquiryMapper.loadById(id);
        if (inquiry == null) {
            throw new RuntimeException("询价单不存在");
        }
        return inquiry;
    }

    private String nextInquiryNo() {
        String prefix = "INQ-" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) + "-";
        Integer max = inquiryMapper.maxDailySeq(prefix);
        return String.format("%s%03d", prefix, (max == null ? 0 : max) + 1);
    }
}
