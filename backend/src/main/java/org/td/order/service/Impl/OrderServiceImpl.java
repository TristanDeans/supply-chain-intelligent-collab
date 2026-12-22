package org.td.order.service.Impl;

import cn.hutool.core.util.IdUtil;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.td.auth.context.LoginUserContext;
import org.td.auth.domain.AuditLog;
import org.td.auth.mapper.AuditLogMapper;
import org.td.auth.service.IAuditLogService;
import org.td.basic.util.PageData;
import org.td.catalog.domain.Material;
import org.td.catalog.mapper.MaterialMapper;
import org.td.demand.domain.DemandItem;
import org.td.demand.domain.ProcurementDemand;
import org.td.demand.mapper.DemandItemMapper;
import org.td.demand.mapper.ProcurementDemandMapper;
import org.td.evaluation.domain.Approval;
import org.td.evaluation.domain.EvaluationResult;
import org.td.evaluation.domain.EvaluationRun;
import org.td.evaluation.mapper.ApprovalMapper;
import org.td.evaluation.mapper.EvaluationResultMapper;
import org.td.evaluation.mapper.EvaluationRunMapper;
import org.td.inquiry.domain.AccessToken;
import org.td.inquiry.domain.Quote;
import org.td.inquiry.domain.QuoteItem;
import org.td.inquiry.mapper.QuoteItemMapper;
import org.td.inquiry.mapper.QuoteMapper;
import org.td.inquiry.service.IAccessTokenService;
import org.td.inquiry.service.INotificationService;
import org.td.inventory.domain.Warehouse;
import org.td.inventory.mapper.WarehouseMapper;
import org.td.inventory.service.IStockService;
import org.td.order.domain.PoItem;
import org.td.order.domain.PurchaseOrder;
import org.td.order.dto.OrderCreateRequest;
import org.td.order.dto.OrderDetailVO;
import org.td.order.dto.OrderItemRequest;
import org.td.order.dto.OrderTimelineItem;
import org.td.order.dto.PublicOrderVO;
import org.td.order.mapper.PoItemMapper;
import org.td.order.mapper.PurchaseOrderMapper;
import org.td.order.query.OrderQuery;
import org.td.order.service.IOrderService;
import org.td.supplier.domain.Supplier;
import org.td.supplier.domain.SupplierQualification;
import org.td.supplier.mapper.SupplierMapper;
import org.td.supplier.mapper.SupplierQualificationMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class OrderServiceImpl implements IOrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderServiceImpl.class);

    private static final Set<String> TERMINAL_STATUS = Set.of("RECEIVED", "CLOSED", "REJECTED", "NEED_MANUAL");
    private static final Set<String> IN_TRANSIT_STATUS = Set.of("SENT", "ACCEPTED", "PARTIALLY_RECEIVED");

    @Autowired
    private PurchaseOrderMapper orderMapper;

    @Autowired
    private PoItemMapper poItemMapper;

    @Autowired
    private ProcurementDemandMapper demandMapper;

    @Autowired
    private DemandItemMapper demandItemMapper;

    @Autowired
    private QuoteMapper quoteMapper;

    @Autowired
    private QuoteItemMapper quoteItemMapper;

    @Autowired
    private SupplierMapper supplierMapper;

    @Autowired
    private SupplierQualificationMapper qualificationMapper;

    @Autowired
    private WarehouseMapper warehouseMapper;

    @Autowired
    private MaterialMapper materialMapper;

    @Autowired
    private EvaluationResultMapper evaluationResultMapper;

    @Autowired
    private EvaluationRunMapper evaluationRunMapper;

    @Autowired
    private IAccessTokenService accessTokenService;

    @Autowired
    private INotificationService notificationService;

    @Autowired
    private IStockService stockService;

    @Autowired
    private IAuditLogService auditLogService;

    @Autowired
    private AuditLogMapper auditLogMapper;

    @Autowired
    private ObjectMapper objectMapper;

    @Value("${td.business.po-confirm-hours:12}")
    private int poConfirmHours;

    @Value("${td.business.po-remind-hours:4}")
    private int poRemindHours;

    @Value("${td.business.po-phone-todo-hours:9}")
    private int poPhoneTodoHours;

    @Value("${td.business.po-max-fallback:3}")
    private int poMaxFallback;

    @Value("${td.business.po-second-confirm-amount:50000}")
    private BigDecimal secondConfirmAmount;

    // ===================== 生成订单草稿（评估确认） =====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PurchaseOrder createDraftFromEvaluation(EvaluationRun run, EvaluationResult result) {
        return createDraftFromEvaluation(run, result, null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PurchaseOrder createDraftFromEvaluation(EvaluationRun run, EvaluationResult result, Long chosenSupplierId) {
        PurchaseOrder existing = orderMapper.loadByEvaluationRunId(run.getId());
        if (existing != null) {
            return withItems(existing);
        }
        Long targetSupplierId = chosenSupplierId != null ? chosenSupplierId
                : (result == null ? null : result.getRecommendedSupplierId());
        if (result == null || targetSupplierId == null) {
            throw new RuntimeException("评估结论缺少推荐供应商，无法生成订单");
        }
        ProcurementDemand demand = demandMapper.loadById(run.getDemandId());
        if (demand == null) {
            throw new RuntimeException("需求不存在");
        }
        Supplier supplier = supplierMapper.loadById(targetSupplierId);
        if (supplier == null) {
            throw new RuntimeException("成交供应商不存在");
        }
        Warehouse warehouse = defaultWarehouse();

        Quote quote = run.getInquiryId() == null ? null
                : quoteMapper.loadLatestByInquiryAndSupplier(run.getInquiryId(), supplier.getId());
        Map<Long, QuoteItem> quoteItemIndex = indexQuoteItems(quote);
        List<DemandItem> demandItems = demandItemMapper.listByDemandId(demand.getId());
        if (demandItems.isEmpty()) {
            throw new RuntimeException("需求没有明细，无法生成订单");
        }

        PurchaseOrder order = new PurchaseOrder();
        order.setId(IdUtil.getSnowflakeNextId());
        order.setPoNo(nextPoNo());
        order.setSupplierId(supplier.getId());
        order.setDemandId(demand.getId());
        order.setEvaluationRunId(run.getId());
        order.setSource("SYSTEM");
        order.setStatus("DRAFT");
        order.setCurrency("CNY");
        order.setWarehouseId(warehouse.getId());
        order.setShipTo(buildShipTo(demand.getDeliveryAddress()));
        order.setPaymentTerms(quote == null ? null : quote.getPaymentTerms());
        order.setExpectedDeliveryDate(quote != null && quote.getDeliveryDays() != null
                ? LocalDate.now().plusDays(quote.getDeliveryDays()) : demand.getExpectedDeliveryDate());
        order.setRemindCount(0);
        order.setCreatedBy(demand.getRequestedBy());

        BigDecimal total = BigDecimal.ZERO;
        int lineNo = 1;
        List<PoItem> poItems = new ArrayList<>();
        for (DemandItem demandItem : demandItems) {
            QuoteItem quoteItem = quoteItemIndex.get(demandItem.getId());
            BigDecimal unitPrice = quoteItem != null ? quoteItem.getUnitPrice()
                    : fallbackUnitPrice(demandItem, quote, demandItems);
            BigDecimal quantity = demandItem.getQuantity();
            BigDecimal lineTotal = unitPrice.multiply(quantity).setScale(4, RoundingMode.HALF_UP);
            total = total.add(lineTotal);

            PoItem poItem = new PoItem();
            poItem.setId(IdUtil.getSnowflakeNextId());
            poItem.setPoId(order.getId());
            poItem.setLineNo(lineNo++);
            poItem.setDemandItemId(demandItem.getId());
            poItem.setMaterialId(resolveMaterialId(demandItem.getMaterialId(), demandItem.getMaterialName()));
            poItem.setMaterialName(demandItem.getMaterialName());
            poItem.setSpec(demandItem.getSpec());
            poItem.setUnit(demandItem.getUnit());
            poItem.setQuantity(quantity);
            poItem.setUnitPrice(unitPrice);
            poItem.setLineTotal(lineTotal);
            poItem.setReceivedQty(BigDecimal.ZERO);
            poItem.setQualifiedQty(BigDecimal.ZERO);
            poItem.setExpectedDate(demandItem.getExpectedDeliveryDate());
            poItem.setStatus("OPEN");
            poItems.add(poItem);
        }
        if (quote != null && quote.getTotalAmount() != null && quote.getTotalAmount().signum() > 0) {
            total = quote.getTotalAmount();
        }
        order.setTotalAmount(total.setScale(4, RoundingMode.HALF_UP));
        orderMapper.save(order);
        for (PoItem poItem : poItems) {
            poItemMapper.save(poItem);
        }
        order.setItems(poItems);

        audit(order.getId(), "PO_DRAFT_CREATE", Map.of(
                "poNo", order.getPoNo(),
                "demandNo", demand.getDemandNo(),
                "supplierId", supplier.getId(),
                "totalAmount", order.getTotalAmount()));
        log.info("评估 {} 生成订单草稿 {}", run.getId(), order.getPoNo());
        return order;
    }

    // ===================== 查询与详情 =====================

    @Override
    public PageData<PurchaseOrder> queryPage(OrderQuery query) {
        Integer total = orderMapper.queryCount(query);
        if (total == null || total == 0) {
            return new PageData<>();
        }
        List<PurchaseOrder> datas = orderMapper.queryData(query);
        for (PurchaseOrder order : datas) {
            Supplier supplier = supplierMapper.loadById(order.getSupplierId());
            order.setSupplierName(supplier == null ? null : supplier.getName());
        }
        return new PageData<>(total, datas);
    }

    @Override
    public OrderDetailVO detail(Long id) {
        PurchaseOrder order = loadOrder(id);
        Supplier supplier = supplierMapper.loadById(order.getSupplierId());
        order.setSupplierName(supplier == null ? null : supplier.getName());
        order.setItems(poItemMapper.listByPoId(id));

        OrderDetailVO vo = new OrderDetailVO();
        vo.setOrder(order);
        vo.setItems(order.getItems());
        vo.setTimeline(buildTimeline(id));
        vo.setChain(buildChain(order));
        if ("EXPIRED".equals(order.getStatus())) {
            vo.setFallbackSuggestion(buildFallbackSuggestion(order));
        }
        return vo;
    }

    // ===================== 发送 / 二次确认 =====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void send(Long id) {
        PurchaseOrder order = loadOrder(id);
        if (!"DRAFT".equals(order.getStatus())) {
            throw new RuntimeException("只有草稿订单可以发送，当前状态：" + order.getStatus());
        }
        Supplier supplier = assertSupplierUsable(order.getSupplierId());
        if (needSecondConfirm(order, supplier)) {
            order.setStatus("PENDING_APPROVAL");
            orderMapper.update(order);
            ensureApproval(order.getId());
            audit(id, "PO_SECOND_CONFIRM", Map.of(
                    "totalAmount", order.getTotalAmount(),
                    "reason", secondConfirmReason(order, supplier)));
            return;
        }
        doSend(order);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void approve(Long id) {
        PurchaseOrder order = loadOrder(id);
        if (!"PENDING_APPROVAL".equals(order.getStatus())) {
            throw new RuntimeException("只有待二次确认的订单可以审批，当前状态：" + order.getStatus());
        }
        order.setStatus("DRAFT");
        orderMapper.update(order);
        ensureApprovalDecided(id, "APPROVED", null);
        audit(id, "PO_APPROVED", Map.of("totalAmount", order.getTotalAmount()));
        doSend(order);
    }

    private void doSend(PurchaseOrder order) {
        Supplier supplier = assertSupplierUsable(order.getSupplierId());
        String rawToken = accessTokenService.issuePoToken(order.getId(), order.getSupplierId());
        LocalDateTime now = LocalDateTime.now();
        order.setStatus("SENT");
        order.setSentAt(now);
        order.setConfirmDeadline(now.plusHours(poConfirmHours));
        order.setRemindCount(0);
        orderMapper.update(order);

        for (PoItem item : poItemMapper.listByPoId(order.getId())) {
            stockService.changeInTransit(resolveMaterialId(item.getMaterialId(), item.getMaterialName()),
                    order.getWarehouseId(), item.getQuantity(),
                    "PO_SEND", order.getId(), "订单 " + order.getPoNo() + " 发送占用在途");
        }
        notificationService.sendPoMail(order.getId(), "PO_SEND");
        audit(order.getId(), "PO_SEND", Map.of(
                "poNo", order.getPoNo(),
                "supplierId", supplier.getId(),
                "totalAmount", order.getTotalAmount(),
                "confirmDeadline", order.getConfirmDeadline().toString(),
                "poUrl", accessTokenService.poUrl(rawToken)));
    }

    // ===================== 代录 / 手工建单 =====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createByOperator(OrderCreateRequest request) {
        if (request == null || request.getSupplierId() == null) {
            throw new IllegalArgumentException("请选择供应商");
        }
        if (request.getItems() == null || request.getItems().isEmpty()) {
            throw new IllegalArgumentException("请至少填写一行明细");
        }
        Supplier supplier = assertSupplierUsable(request.getSupplierId());
        Warehouse warehouse = request.getWarehouseId() == null ? defaultWarehouse()
                : warehouseMapper.loadById(request.getWarehouseId());
        if (warehouse == null) {
            throw new RuntimeException("仓库不存在");
        }
        boolean phone = !"MANUAL".equalsIgnoreCase(request.getSource());

        PurchaseOrder order = new PurchaseOrder();
        order.setId(IdUtil.getSnowflakeNextId());
        order.setPoNo(nextPoNo());
        order.setSupplierId(supplier.getId());
        order.setDemandId(request.getDemandId());
        order.setSource(phone ? "PHONE" : "MANUAL");
        order.setStatus(phone ? "ACCEPTED" : "DRAFT");
        order.setCurrency("CNY");
        order.setWarehouseId(warehouse.getId());
        order.setShipTo(buildShipTo(request.getDeliveryAddress() == null || request.getDeliveryAddress().isBlank()
                ? warehouse.getAddress() : request.getDeliveryAddress()));
        order.setPaymentTerms(request.getPaymentTerms());
        order.setExpectedDeliveryDate(request.getExpectedDeliveryDate());
        order.setRemindCount(0);
        order.setCreatedBy(LoginUserContext.currentUserId());

        BigDecimal total = BigDecimal.ZERO;
        int lineNo = 1;
        List<PoItem> items = new ArrayList<>();
        for (OrderItemRequest row : request.getItems()) {
            if (row.getMaterialName() == null || row.getMaterialName().isBlank()) {
                throw new IllegalArgumentException("第 " + lineNo + " 行物料名称必填");
            }
            if (row.getQuantity() == null || row.getQuantity().signum() <= 0) {
                throw new IllegalArgumentException("第 " + lineNo + " 行数量必须大于 0");
            }
            BigDecimal unitPrice = row.getUnitPrice() == null ? BigDecimal.ZERO : row.getUnitPrice();
            BigDecimal lineTotal = unitPrice.multiply(row.getQuantity()).setScale(4, RoundingMode.HALF_UP);
            total = total.add(lineTotal);

            PoItem item = new PoItem();
            item.setId(IdUtil.getSnowflakeNextId());
            item.setPoId(order.getId());
            item.setLineNo(lineNo++);
            item.setMaterialId(resolveMaterialId(row.getMaterialId(), row.getMaterialName()));
            item.setMaterialName(row.getMaterialName());
            item.setSpec(row.getSpec());
            item.setUnit(row.getUnit() == null ? "个" : row.getUnit());
            item.setQuantity(row.getQuantity());
            item.setUnitPrice(unitPrice);
            item.setLineTotal(lineTotal);
            item.setReceivedQty(BigDecimal.ZERO);
            item.setQualifiedQty(BigDecimal.ZERO);
            item.setExpectedDate(request.getExpectedDeliveryDate());
            item.setStatus("OPEN");
            items.add(item);
        }
        order.setTotalAmount(total.setScale(4, RoundingMode.HALF_UP));
        if (phone) {
            order.setAcceptedAt(LocalDateTime.now());
        }
        orderMapper.save(order);
        for (PoItem item : items) {
            poItemMapper.save(item);
        }
        if (phone) {
            for (PoItem item : items) {
                stockService.changeInTransit(item.getMaterialId(), order.getWarehouseId(), item.getQuantity(),
                        "PO_SEND", order.getId(), "电话单 " + order.getPoNo() + " 占用在途");
            }
        }
        audit(order.getId(), phone ? "PO_PHONE_CREATE" : "PO_CREATE", Map.of(
                "poNo", order.getPoNo(),
                "supplierId", supplier.getId(),
                "totalAmount", order.getTotalAmount()));
        return order.getId();
    }

    // ===================== 关闭 / 替补 =====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void close(Long id, String reason) {
        PurchaseOrder order = loadOrder(id);
        if ("CLOSED".equals(order.getStatus()) || "RECEIVED".equals(order.getStatus())) {
            throw new RuntimeException("订单已结束，不能关闭");
        }
        boolean releaseStock = IN_TRANSIT_STATUS.contains(order.getStatus());
        order.setStatus("CLOSED");
        order.setClosedAt(LocalDateTime.now());
        order.setCloseReason(reason);
        orderMapper.update(order);
        if (releaseStock) {
            releaseInTransit(order, "PO_CLOSE", "订单关闭释放在途");
        }
        accessTokenService.revokeByPo(order.getId());
        notificationService.sendPoMail(order.getId(), "PO_CLOSE");
        ensureApprovalDecided(id, "REJECTED", reason);
        audit(id, "PO_CLOSE", Map.of("reason", reason == null ? "" : reason));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createFallback(Long id) {
        PurchaseOrder order = loadOrder(id);
        if (!"EXPIRED".equals(order.getStatus())) {
            throw new RuntimeException("只有超时作废的订单可以发送替补");
        }
        Map<String, Object> suggestion = buildFallbackSuggestion(order);
        if (!Boolean.TRUE.equals(suggestion.get("canFallback"))) {
            throw new RuntimeException(String.valueOf(suggestion.getOrDefault("reason", "没有可用的替补供应商")));
        }
        Long supplierId = toLong(suggestion.get("supplierId"));
        Supplier supplier = assertSupplierUsable(supplierId);
        EvaluationRun run = order.getEvaluationRunId() == null ? null
                : evaluationRunMapper.loadById(order.getEvaluationRunId());
        Quote quote = run == null || run.getInquiryId() == null ? null
                : quoteMapper.loadLatestByInquiryAndSupplier(run.getInquiryId(), supplierId);
        Map<Long, QuoteItem> quoteItemIndex = indexQuoteItems(quote);

        PurchaseOrder next = new PurchaseOrder();
        next.setId(IdUtil.getSnowflakeNextId());
        next.setPoNo(nextPoNo());
        next.setSupplierId(supplierId);
        next.setDemandId(order.getDemandId());
        next.setEvaluationRunId(order.getEvaluationRunId());
        next.setSource("SYSTEM");
        next.setStatus("DRAFT");
        next.setCurrency("CNY");
        next.setWarehouseId(order.getWarehouseId());
        next.setShipTo(order.getShipTo());
        next.setPaymentTerms(quote == null ? order.getPaymentTerms() : quote.getPaymentTerms());
        next.setExpectedDeliveryDate(quote != null && quote.getDeliveryDays() != null
                ? LocalDate.now().plusDays(quote.getDeliveryDays()) : order.getExpectedDeliveryDate());
        next.setPreviousPoId(order.getId());
        next.setFallbackRank(suggestion.get("rank") == null ? null : Integer.valueOf(String.valueOf(suggestion.get("rank"))));
        next.setRemindCount(0);
        next.setCreatedBy(order.getCreatedBy());

        BigDecimal total = BigDecimal.ZERO;
        List<PoItem> items = new ArrayList<>();
        for (PoItem source : poItemMapper.listByPoId(order.getId())) {
            QuoteItem quoteItem = source.getDemandItemId() == null ? null
                    : quoteItemIndex.get(source.getDemandItemId());
            BigDecimal unitPrice = quoteItem == null ? source.getUnitPrice() : quoteItem.getUnitPrice();
            BigDecimal lineTotal = unitPrice.multiply(source.getQuantity()).setScale(4, RoundingMode.HALF_UP);
            total = total.add(lineTotal);

            PoItem item = new PoItem();
            item.setId(IdUtil.getSnowflakeNextId());
            item.setPoId(next.getId());
            item.setLineNo(source.getLineNo());
            item.setDemandItemId(source.getDemandItemId());
            item.setMaterialId(source.getMaterialId());
            item.setMaterialName(source.getMaterialName());
            item.setSpec(source.getSpec());
            item.setUnit(source.getUnit());
            item.setQuantity(source.getQuantity());
            item.setUnitPrice(unitPrice);
            item.setLineTotal(lineTotal);
            item.setReceivedQty(BigDecimal.ZERO);
            item.setQualifiedQty(BigDecimal.ZERO);
            item.setExpectedDate(source.getExpectedDate());
            item.setStatus("OPEN");
            items.add(item);
        }
        if (quote != null && quote.getTotalAmount() != null && quote.getTotalAmount().signum() > 0) {
            total = quote.getTotalAmount();
        }
        next.setTotalAmount(total.setScale(4, RoundingMode.HALF_UP));
        orderMapper.save(next);
        for (PoItem item : items) {
            poItemMapper.save(item);
        }
        audit(order.getId(), "PO_FALLBACK", Map.of(
                "newPoId", next.getId(),
                "newPoNo", next.getPoNo(),
                "supplierId", supplierId,
                "fallbackRank", next.getFallbackRank() == null ? 0 : next.getFallbackRank()));
        doSend(next);
        return next.getId();
    }

    // ===================== 供应商公开页 =====================

    @Override
    public PublicOrderVO publicView(String token) {
        AccessToken accessToken = accessTokenService.validatePoToken(token);
        PurchaseOrder order = loadOrder(accessToken.getPoId());
        Supplier supplier = supplierMapper.loadById(order.getSupplierId());
        boolean expired = order.getConfirmDeadline() != null && LocalDateTime.now().isAfter(order.getConfirmDeadline());

        PublicOrderVO vo = new PublicOrderVO();
        vo.setPoNo(order.getPoNo());
        vo.setStatus(order.getStatus());
        vo.setSupplierName(supplier == null ? null : supplier.getName());
        vo.setTotalAmount(order.getTotalAmount());
        vo.setPaymentTerms(order.getPaymentTerms());
        vo.setExpectedDeliveryDate(order.getExpectedDeliveryDate());
        vo.setShipToAddress(shipToAddress(order.getShipTo()));
        vo.setConfirmDeadline(order.getConfirmDeadline());
        vo.setExpired(expired);
        vo.setCanConfirm("SENT".equals(order.getStatus()) && !expired);
        vo.setRejectReason(order.getRejectReason());
        vo.setCloseReason(order.getCloseReason());
        vo.setItems(poItemMapper.listByPoId(order.getId()));
        accessTokenService.touchVisit(accessToken.getId());
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void accept(String token) {
        PurchaseOrder order = confirmableOrder(token);
        order.setStatus("ACCEPTED");
        order.setAcceptedAt(LocalDateTime.now());
        orderMapper.update(order);
        audit(order.getId(), "PO_ACCEPT", Map.of("poNo", order.getPoNo()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void reject(String token, String reason) {
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("请填写拒绝原因");
        }
        PurchaseOrder order = confirmableOrder(token);
        order.setStatus("REJECTED");
        order.setRejectedAt(LocalDateTime.now());
        order.setRejectReason(reason);
        orderMapper.update(order);
        releaseInTransit(order, "PO_REJECT", "供应商拒绝，释放在途");
        accessTokenService.revokeByPo(order.getId());
        audit(order.getId(), "PO_REJECT", Map.of("reason", reason));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void reschedule(String token, LocalDate expectedDate, String reason) {
        if (expectedDate == null) {
            throw new IllegalArgumentException("请选择期望到货日期");
        }
        PurchaseOrder order = confirmableOrder(token);
        order.setExpectedDeliveryDate(expectedDate);
        orderMapper.update(order);
        Map<String, Object> trace = new LinkedHashMap<>();
        trace.put("expectedDate", expectedDate.toString());
        trace.put("reason", reason == null ? "" : reason);
        audit(order.getId(), "PO_RESCHEDULE", trace);
    }

    // ===================== 定时任务 =====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remindScan() {
        LocalDateTime now = LocalDateTime.now();
        for (PurchaseOrder order : orderMapper.listByStatus("SENT")) {
            if (order.getSentAt() == null || order.getRemindCount() == null) {
                continue;
            }
            if (order.getRemindCount() == 0
                    && now.isAfter(order.getSentAt().plusHours(poRemindHours))) {
                notificationService.sendPoMail(order.getId(), "PO_REMIND");
                order.setRemindCount(1);
                orderMapper.update(order);
                audit(order.getId(), "PO_REMIND", Map.of("hours", poRemindHours));
            } else if (order.getRemindCount() == 1
                    && now.isAfter(order.getSentAt().plusHours(poPhoneTodoHours))) {
                order.setRemindCount(2);
                orderMapper.update(order);
                audit(order.getId(), "PO_PHONE_TODO", Map.of("hours", poPhoneTodoHours));
            }
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void timeoutScan() {
        LocalDateTime now = LocalDateTime.now();
        for (PurchaseOrder order : orderMapper.listByStatus("SENT")) {
            if (order.getConfirmDeadline() == null || now.isBefore(order.getConfirmDeadline())) {
                continue;
            }
            order.setStatus("EXPIRED");
            order.setExpiredAt(now);
            Map<String, Object> suggestion = buildFallbackSuggestion(order);
            if (!Boolean.TRUE.equals(suggestion.get("canFallback"))) {
                order.setStatus("NEED_MANUAL");
            }
            orderMapper.update(order);
            releaseInTransit(order, "PO_EXPIRE", "确认超时作废，释放在途");
            accessTokenService.revokeByPo(order.getId());
            notificationService.sendPoMail(order.getId(), "PO_CLOSE");
            audit(order.getId(), "EXPIRED".equals(order.getStatus()) ? "PO_EXPIRE" : "PO_NEED_MANUAL", Map.of(
                    "confirmDeadline", order.getConfirmDeadline().toString(),
                    "suggestion", suggestion));
            log.info("订单 {} 确认超时，状态 {}", order.getPoNo(), order.getStatus());
        }
    }

    @Override
    public List<Map<String, Object>> todos() {
        List<Map<String, Object>> todos = new ArrayList<>();
        for (PurchaseOrder order : orderMapper.listByStatus("PENDING_APPROVAL")) {
            todos.add(todo("PO_SECOND_CONFIRM", "订单待二次确认", order, "金额 "
                    + (order.getTotalAmount() == null ? "0" : order.getTotalAmount().toPlainString()) + " 元"));
        }
        for (PurchaseOrder order : orderMapper.listByStatus("SENT")) {
            if (order.getRemindCount() != null && order.getRemindCount() >= 2) {
                todos.add(todo("PO_PHONE_TODO", "订单 9 小时未确认，请电话催办", order,
                        "截止 " + (order.getConfirmDeadline() == null ? "-" : order.getConfirmDeadline())));
            }
        }
        for (PurchaseOrder order : orderMapper.listByStatus("EXPIRED")) {
            Map<String, Object> suggestion = buildFallbackSuggestion(order);
            if (Boolean.TRUE.equals(suggestion.get("canFallback"))) {
                Map<String, Object> item = todo("PO_FALLBACK", "订单超时，可发送替补", order,
                        "候选：" + suggestion.get("supplierName") + "（第 " + suggestion.get("rank") + " 名）");
                item.put("suggestion", suggestion);
                todos.add(item);
            }
        }
        return todos;
    }

    // ===================== 内部工具方法 =====================

    private PurchaseOrder confirmableOrder(String token) {
        AccessToken accessToken = accessTokenService.validatePoToken(token);
        PurchaseOrder order = loadOrder(accessToken.getPoId());
        if (!"SENT".equals(order.getStatus())) {
            throw new RuntimeException("订单当前状态不可操作：" + order.getStatus());
        }
        if (order.getConfirmDeadline() != null && LocalDateTime.now().isAfter(order.getConfirmDeadline())) {
            throw new RuntimeException("订单确认已超时，链接已失效");
        }
        return order;
    }

    private PurchaseOrder loadOrder(Long id) {
        PurchaseOrder order = orderMapper.loadById(id);
        if (order == null) {
            throw new RuntimeException("订单不存在");
        }
        return order;
    }

    private PurchaseOrder withItems(PurchaseOrder order) {
        order.setItems(poItemMapper.listByPoId(order.getId()));
        return order;
    }

    private Supplier assertSupplierUsable(Long supplierId) {
        Supplier supplier = supplierMapper.loadById(supplierId);
        if (supplier == null) {
            throw new RuntimeException("供应商不存在");
        }
        if (!"ACTIVE".equals(supplier.getStatus())) {
            throw new RuntimeException("供应商未启用，不能下单：" + supplier.getName());
        }
        for (SupplierQualification qualification : qualificationMapper.listBySupplierId(supplierId)) {
            if (qualification.getValidUntil() != null
                    && qualification.getValidUntil().isBefore(LocalDate.now())) {
                throw new RuntimeException("供应商资质已过期（" + qualification.getQualType()
                        + " " + qualification.getValidUntil() + "），不能下单");
            }
        }
        return supplier;
    }

    private boolean needSecondConfirm(PurchaseOrder order, Supplier supplier) {
        boolean amountBig = order.getTotalAmount() != null
                && order.getTotalAmount().compareTo(secondConfirmAmount) >= 0;
        boolean firstOrderNewSupplier = "NEW".equals(supplier.getRatingTag())
                && orderMapper.countBySupplier(supplier.getId()) == 0;
        return amountBig || firstOrderNewSupplier;
    }

    private String secondConfirmReason(PurchaseOrder order, Supplier supplier) {
        List<String> reasons = new ArrayList<>();
        if (order.getTotalAmount() != null && order.getTotalAmount().compareTo(secondConfirmAmount) >= 0) {
            reasons.add("金额不低于 " + secondConfirmAmount.toPlainString() + " 元");
        }
        if ("NEW".equals(supplier.getRatingTag()) && orderMapper.countBySupplier(supplier.getId()) == 0) {
            reasons.add("新供应商首单");
        }
        return String.join("；", reasons);
    }

    private void releaseInTransit(PurchaseOrder order, String sourceType, String remark) {
        for (PoItem item : poItemMapper.listByPoId(order.getId())) {
            stockService.changeInTransit(resolveMaterialId(item.getMaterialId(), item.getMaterialName()),
                    order.getWarehouseId(), item.getQuantity().negate(), sourceType, order.getId(), remark);
        }
    }

    /**
     * 需求明细可能只填了物料名称，这里按名称回填物料主档 ID，保证库存能落到具体物料。
     */
    private Long resolveMaterialId(Long materialId, String materialName) {
        if (materialId != null) {
            return materialId;
        }
        if (materialName == null || materialName.isBlank()) {
            return null;
        }
        Material material = materialMapper.loadByFuzzyName(materialName.trim());
        return material == null ? null : material.getId();
    }

    private Map<Long, QuoteItem> indexQuoteItems(Quote quote) {
        Map<Long, QuoteItem> index = new LinkedHashMap<>();
        if (quote == null) {
            return index;
        }
        for (QuoteItem item : quoteItemMapper.listByQuoteId(quote.getId())) {
            if (item.getDemandItemId() != null) {
                index.put(item.getDemandItemId(), item);
            }
        }
        return index;
    }

    private BigDecimal fallbackUnitPrice(DemandItem demandItem, Quote quote, List<DemandItem> demandItems) {
        if (demandItem.getTargetPrice() != null && demandItem.getTargetPrice().signum() > 0) {
            return demandItem.getTargetPrice();
        }
        if (quote != null && quote.getTotalAmount() != null) {
            BigDecimal quantity = BigDecimal.ZERO;
            for (DemandItem item : demandItems) {
                if (item.getQuantity() != null) {
                    quantity = quantity.add(item.getQuantity());
                }
            }
            if (quantity.signum() > 0) {
                return quote.getTotalAmount().divide(quantity, 4, RoundingMode.HALF_UP);
            }
        }
        return BigDecimal.ZERO;
    }

    private Warehouse defaultWarehouse() {
        List<Warehouse> warehouses = warehouseMapper.loadActive();
        if (warehouses.isEmpty()) {
            throw new RuntimeException("没有可用仓库");
        }
        return warehouses.get(0);
    }

    private String buildShipTo(String address) {
        Map<String, Object> shipTo = new LinkedHashMap<>();
        shipTo.put("name", "采购部");
        shipTo.put("phone", null);
        shipTo.put("address", address);
        try {
            return objectMapper.writeValueAsString(shipTo);
        } catch (Exception e) {
            return "{\"name\":\"采购部\"}";
        }
    }

    private String shipToAddress(String shipToJson) {
        if (shipToJson == null || shipToJson.isBlank()) {
            return "";
        }
        try {
            JsonNode node = objectMapper.readTree(shipToJson);
            return node.path("address").asText("");
        } catch (Exception e) {
            return "";
        }
    }

    private String nextPoNo() {
        String prefix = "PO-" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) + "-";
        Integer max = orderMapper.maxDailySeq(prefix);
        return String.format("%s%03d", prefix, (max == null ? 0 : max) + 1);
    }

    private List<OrderTimelineItem> buildTimeline(Long poId) {
        List<OrderTimelineItem> timeline = new ArrayList<>();
        for (AuditLog auditLog : auditLogMapper.listByResource("purchase_order", String.valueOf(poId))) {
            OrderTimelineItem item = new OrderTimelineItem();
            item.setAction(auditLog.getAction());
            item.setActionText(actionText(auditLog.getAction()));
            item.setDetail(auditLog.getDetail());
            item.setUsername(auditLog.getUsername());
            item.setCreatedAt(auditLog.getCreatedAt());
            timeline.add(item);
        }
        return timeline;
    }

    private String actionText(String action) {
        if (action == null) {
            return "";
        }
        return switch (action) {
            case "PO_DRAFT_CREATE" -> "生成订单草稿";
            case "PO_SECOND_CONFIRM" -> "提交二次确认";
            case "PO_APPROVED" -> "二次确认通过";
            case "PO_SEND" -> "已发送，等待供应商确认";
            case "PO_REMIND" -> "4 小时未确认，已发提醒邮件";
            case "PO_PHONE_TODO" -> "9 小时未确认，已生成电话催办待办";
            case "PO_ACCEPT" -> "供应商已接受";
            case "PO_REJECT" -> "供应商拒绝";
            case "PO_RESCHEDULE" -> "供应商申请改期";
            case "PO_EXPIRE" -> "12 小时未确认，自动作废";
            case "PO_NEED_MANUAL" -> "超时且无替补，需人工处理";
            case "PO_FALLBACK" -> "已发送替补订单";
            case "PO_CLOSE" -> "订单关闭";
            case "PO_PHONE_CREATE" -> "代录电话订单";
            case "PO_CREATE" -> "手工创建订单";
            default -> action;
        };
    }

    private List<Map<String, Object>> buildChain(PurchaseOrder order) {
        List<PurchaseOrder> chain = chainOrders(order);
        List<Map<String, Object>> result = new ArrayList<>();
        for (PurchaseOrder node : chain) {
            Supplier supplier = supplierMapper.loadById(node.getSupplierId());
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", node.getId());
            item.put("poNo", node.getPoNo());
            item.put("status", node.getStatus());
            item.put("supplierId", node.getSupplierId());
            item.put("supplierName", supplier == null ? null : supplier.getName());
            item.put("previousPoId", node.getPreviousPoId());
            item.put("fallbackRank", node.getFallbackRank());
            result.add(item);
        }
        return result;
    }

    private List<PurchaseOrder> chainOrders(PurchaseOrder order) {
        List<PurchaseOrder> siblings = order.getEvaluationRunId() == null
                ? orderMapper.listByDemandId(order.getDemandId())
                : orderMapper.listByEvaluationRunId(order.getEvaluationRunId());
        if (siblings.isEmpty()) {
            List<PurchaseOrder> single = new ArrayList<>();
            single.add(order);
            return single;
        }
        return siblings;
    }

    private Map<String, Object> buildFallbackSuggestion(PurchaseOrder order) {
        Map<String, Object> result = new LinkedHashMap<>();
        if (order.getEvaluationRunId() == null) {
            return result;
        }
        EvaluationResult evaluationResult = evaluationResultMapper.loadByRunId(order.getEvaluationRunId());
        if (evaluationResult == null || evaluationResult.getRanking() == null) {
            return result;
        }
        List<Map<String, Object>> ranking;
        try {
            ranking = objectMapper.readValue(evaluationResult.getRanking(), new TypeReference<>() {
            });
        } catch (Exception e) {
            return result;
        }
        List<PurchaseOrder> chain = chainOrders(order);
        Set<Long> used = new LinkedHashSet<>();
        for (PurchaseOrder node : chain) {
            used.add(node.getSupplierId());
        }
        if (chain.size() >= poMaxFallback + 1) {
            result.put("canFallback", false);
            result.put("reason", "连续替补已达上限（原单 + " + poMaxFallback + " 次替补），需人工处理");
            result.put("chainLength", chain.size());
            return result;
        }
        for (Map<String, Object> row : ranking) {
            Long supplierId = toLong(row.get("supplierId"));
            if (supplierId == null || used.contains(supplierId)) {
                continue;
            }
            Supplier supplier = supplierMapper.loadById(supplierId);
            result.put("supplierId", supplierId);
            result.put("supplierName", supplier == null ? row.get("supplierName") : supplier.getName());
            result.put("rank", row.get("rank"));
            result.put("score", row.get("score"));
            result.put("reason", row.get("reason"));
            result.put("chainLength", chain.size());
            result.put("canFallback", supplier != null && "ACTIVE".equals(supplier.getStatus()));
            if (!Boolean.TRUE.equals(result.get("canFallback"))) {
                result.put("reason", "下一家供应商未启用或不存在");
            }
            return result;
        }
        result.put("canFallback", false);
        result.put("reason", "评估排名里没有可用的替补供应商");
        return result;
    }

    private Map<String, Object> todo(String type, String title, PurchaseOrder order, String detail) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("type", type);
        item.put("title", title);
        item.put("poId", order.getId());
        item.put("poNo", order.getPoNo());
        item.put("status", order.getStatus());
        item.put("totalAmount", order.getTotalAmount());
        item.put("detail", detail);
        item.put("createdAt", order.getCreatedAt());
        item.put("confirmDeadline", order.getConfirmDeadline());
        return item;
    }

    private Long toLong(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        try {
            return Long.valueOf(String.valueOf(value));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private void ensureApproval(Long poId) {
        Approval approval = approvalMapper.loadByBiz("PO", poId);
        if (approval != null && "PENDING".equals(approval.getStatus())) {
            return;
        }
        Approval entity = new Approval();
        entity.setId(IdUtil.getSnowflakeNextId());
        entity.setBizType("PO");
        entity.setBizId(poId);
        entity.setStatus("PENDING");
        approvalMapper.save(entity);
    }

    private void ensureApprovalDecided(Long poId, String status, String comment) {
        Approval approval = approvalMapper.loadByBiz("PO", poId);
        if (approval == null) {
            return;
        }
        approvalMapper.decide(approval.getId(), status, LoginUserContext.currentUserId(),
                comment, LocalDateTime.now());
    }

    @Autowired
    private ApprovalMapper approvalMapper;

    private void audit(Long poId, String action, Object detail) {
        auditLogService.record(action, "purchase_order", poId, detail);
    }
}
