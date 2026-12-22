package org.td.receipt.service.Impl;

import cn.hutool.core.util.IdUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.td.auth.context.LoginUserContext;
import org.td.auth.service.IAuditLogService;
import org.td.basic.util.PageData;
import org.td.inventory.service.IStockService;
import org.td.order.domain.PoItem;
import org.td.order.domain.PurchaseOrder;
import org.td.order.mapper.PoItemMapper;
import org.td.order.mapper.PurchaseOrderMapper;
import org.td.receipt.domain.PoReceipt;
import org.td.receipt.domain.ReceiptItem;
import org.td.receipt.dto.ReceiptCreateRequest;
import org.td.receipt.dto.ReceiptDetailVO;
import org.td.receipt.mapper.PoReceiptMapper;
import org.td.receipt.mapper.ReceiptItemMapper;
import org.td.receipt.query.ReceiptQuery;
import org.td.receipt.service.IReceiptService;
import org.td.supplier.domain.TradeRecord;
import org.td.supplier.mapper.TradeRecordMapper;
import org.td.supplier.service.ISupplierRatingService;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class ReceiptServiceImpl implements IReceiptService {

    private static final Logger log = LoggerFactory.getLogger(ReceiptServiceImpl.class);

    private static final Set<String> RECEIVABLE_STATUS = Set.of("SENT", "ACCEPTED", "PARTIALLY_RECEIVED");

    @Autowired
    private PoReceiptMapper receiptMapper;

    @Autowired
    private ReceiptItemMapper receiptItemMapper;

    @Autowired
    private PurchaseOrderMapper orderMapper;

    @Autowired
    private PoItemMapper poItemMapper;

    @Autowired
    private IStockService stockService;

    @Autowired
    private TradeRecordMapper tradeRecordMapper;

    @Autowired
    private ISupplierRatingService supplierRatingService;

    @Autowired
    private IAuditLogService auditLogService;

    @Override
    public PageData<PoReceipt> queryPage(ReceiptQuery query) {
        Integer total = receiptMapper.queryCount(query);
        if (total == null || total == 0) {
            return new PageData<>();
        }
        return new PageData<>(total, receiptMapper.queryData(query));
    }

    @Override
    public ReceiptDetailVO detail(Long id) {
        PoReceipt receipt = receiptMapper.loadById(id);
        if (receipt == null) {
            throw new RuntimeException("到货单不存在");
        }
        ReceiptDetailVO vo = new ReceiptDetailVO();
        vo.setReceipt(receipt);
        vo.setItems(receiptItemMapper.listByReceiptId(id));
        PurchaseOrder order = orderMapper.loadById(receipt.getPoId());
        if (order != null) {
            order.setItems(poItemMapper.listByPoId(order.getId()));
            vo.setOrder(order);
        }
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(ReceiptCreateRequest request) {
        if (request == null || request.getPoId() == null) {
            throw new IllegalArgumentException("请选择采购订单");
        }
        if (request.getItems() == null || request.getItems().isEmpty()) {
            throw new IllegalArgumentException("请填写到货明细");
        }
        PurchaseOrder order = orderMapper.loadById(request.getPoId());
        if (order == null) {
            throw new RuntimeException("订单不存在");
        }
        if (!RECEIVABLE_STATUS.contains(order.getStatus())) {
            throw new RuntimeException("订单当前状态不可登记到货：" + order.getStatus());
        }

        PoReceipt receipt = new PoReceipt();
        receipt.setId(IdUtil.getSnowflakeNextId());
        receipt.setReceiptNo(nextReceiptNo());
        receipt.setPoId(order.getId());
        receipt.setArrivalAt(request.getArrivalAt() == null ? LocalDateTime.now() : request.getArrivalAt());
        receipt.setInspectorId(LoginUserContext.currentUserId());
        receipt.setStatus("CREATED");
        receipt.setRemark(request.getRemark());
        receiptMapper.save(receipt);

        List<ReceiptItem> saved = new ArrayList<>();
        for (ReceiptCreateRequest.ReceiptItemRequest row : request.getItems()) {
            if (row.getPoItemId() == null) {
                throw new IllegalArgumentException("到货明细缺少订单行");
            }
            PoItem poItem = poItemMapper.loadById(row.getPoItemId());
            if (poItem == null || !order.getId().equals(poItem.getPoId())) {
                throw new RuntimeException("订单行不存在或不属于该订单");
            }
            BigDecimal received = nvl(row.getReceivedQty());
            BigDecimal qualified = nvl(row.getQualifiedQty());
            BigDecimal unqualified = nvl(row.getUnqualifiedQty());
            if (received.signum() <= 0) {
                throw new IllegalArgumentException("实收数量必须大于 0");
            }
            if (qualified.add(unqualified).compareTo(received) != 0) {
                throw new IllegalArgumentException("合格 + 不合格必须等于实收数量");
            }
            BigDecimal already = nvl(poItem.getReceivedQty());
            BigDecimal left = nvl(poItem.getQuantity()).subtract(already);
            if (received.compareTo(left) > 0) {
                throw new IllegalArgumentException("实收数量超过订单剩余数量（剩余 " + left.toPlainString() + "）");
            }

            ReceiptItem item = new ReceiptItem();
            item.setId(IdUtil.getSnowflakeNextId());
            item.setReceiptId(receipt.getId());
            item.setPoItemId(poItem.getId());
            item.setReceivedQty(received);
            item.setQualifiedQty(qualified);
            item.setUnqualifiedQty(unqualified);
            item.setUnqualifiedReason(row.getUnqualifiedReason());
            receiptItemMapper.save(item);
            saved.add(item);

            Long materialId = poItem.getMaterialId();
            stockService.change(materialId, order.getWarehouseId(), "PENDING", received,
                    "PO_RECEIPT", receipt.getId(), "到货登记 " + receipt.getReceiptNo() + " 待检");
        }

        Map<String, Object> trace = new LinkedHashMap<>();
        trace.put("receiptNo", receipt.getReceiptNo());
        trace.put("poNo", order.getPoNo());
        trace.put("itemCount", saved.size());
        auditLogService.record("RECEIPT_CREATE", "po_receipt", receipt.getId(), trace);
        return receipt.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void confirm(Long id) {
        PoReceipt receipt = receiptMapper.loadById(id);
        if (receipt == null) {
            throw new RuntimeException("到货单不存在");
        }
        if (!"CREATED".equals(receipt.getStatus()) && !"INSPECTING".equals(receipt.getStatus())) {
            throw new RuntimeException("该到货单已确认入库，不能重复操作");
        }
        PurchaseOrder order = orderMapper.loadById(receipt.getPoId());
        if (order == null) {
            throw new RuntimeException("订单不存在");
        }
        List<ReceiptItem> items = receiptItemMapper.listByReceiptId(id);
        if (items.isEmpty()) {
            throw new RuntimeException("到货单没有明细");
        }

        boolean anyUnqualified = false;
        BigDecimal totalReceived = BigDecimal.ZERO;
        BigDecimal totalQualified = BigDecimal.ZERO;
        for (ReceiptItem item : items) {
            PoItem poItem = poItemMapper.loadById(item.getPoItemId());
            if (poItem == null) {
                continue;
            }
            if (nvl(item.getUnqualifiedQty()).signum() > 0) {
                anyUnqualified = true;
            }
            totalReceived = totalReceived.add(nvl(item.getReceivedQty()));
            totalQualified = totalQualified.add(nvl(item.getQualifiedQty()));

            Long materialId = poItem.getMaterialId();
            stockService.change(materialId, order.getWarehouseId(), "PENDING",
                    nvl(item.getReceivedQty()).negate(), "PO_RECEIPT", receipt.getId(), "入库完成，扣待检");
            stockService.change(materialId, order.getWarehouseId(), "IN_TRANSIT",
                    nvl(item.getReceivedQty()).negate(), "PO_RECEIPT", receipt.getId(), "入库完成，扣在途");
            stockService.change(materialId, order.getWarehouseId(), "ON_HAND",
                    nvl(item.getQualifiedQty()), "PO_RECEIPT", receipt.getId(), "入库完成，合格记在库");

            poItem.setReceivedQty(nvl(poItem.getReceivedQty()).add(nvl(item.getReceivedQty())));
            poItem.setQualifiedQty(nvl(poItem.getQualifiedQty()).add(nvl(item.getQualifiedQty())));
            poItem.setStatus(poItem.getReceivedQty().compareTo(nvl(poItem.getQuantity())) >= 0 ? "CLOSED" : "PARTIAL");
            poItemMapper.update(poItem);
        }

        receipt.setStatus(anyUnqualified ? "PARTIAL_PASS" : "STOCKED");
        receiptMapper.update(receipt);

        boolean allClosed = true;
        for (PoItem poItem : poItemMapper.listByPoId(order.getId())) {
            if (!"CLOSED".equals(poItem.getStatus())) {
                allClosed = false;
                break;
            }
        }
        order.setStatus(allClosed ? "RECEIVED" : "PARTIALLY_RECEIVED");
        orderMapper.update(order);

        writeTradeRecords(order, receipt, totalReceived, totalQualified, anyUnqualified);
        try {
            supplierRatingService.recalculate(order.getSupplierId());
            tradeRecordMapper.markConsumed(order.getSupplierId());
        } catch (Exception e) {
            log.warn("到货后重算供应商评级失败：supplierId={}", order.getSupplierId(), e);
        }

        Map<String, Object> trace = new LinkedHashMap<>();
        trace.put("receiptNo", receipt.getReceiptNo());
        trace.put("poNo", order.getPoNo());
        trace.put("received", totalReceived);
        trace.put("qualified", totalQualified);
        trace.put("orderStatus", order.getStatus());
        auditLogService.record("RECEIPT_CONFIRM", "po_receipt", receipt.getId(), trace);
    }

    private void writeTradeRecords(PurchaseOrder order, PoReceipt receipt,
                                   BigDecimal received, BigDecimal qualified, boolean anyUnqualified) {
        LocalDate arrival = receipt.getArrivalAt() == null ? LocalDate.now() : receipt.getArrivalAt().toLocalDate();
        LocalDate expected = order.getExpectedDeliveryDate();
        boolean onTime = expected == null || !arrival.isAfter(expected);
        insertTrade(order, onTime ? "ON_TIME" : "DELAY", null, arrival);

        if (anyUnqualified) {
            BigDecimal ratio = received.signum() == 0 ? BigDecimal.ZERO
                    : qualified.divide(received, 4, RoundingMode.HALF_UP);
            insertTrade(order, "QUALITY_FAIL", ratio, arrival);
        }
    }

    private void insertTrade(PurchaseOrder order, String type, BigDecimal value, LocalDate occurredAt) {
        TradeRecord record = new TradeRecord();
        record.setId(IdUtil.getSnowflakeNextId());
        record.setSupplierId(order.getSupplierId());
        record.setPoId(order.getId());
        record.setRecordType(type);
        record.setValue(value);
        record.setOccurredAt(occurredAt.atStartOfDay());
        record.setConsumed(0);
        tradeRecordMapper.save(record);
    }

    private BigDecimal nvl(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private String nextReceiptNo() {
        String prefix = "RCV-" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) + "-";
        Integer max = receiptMapper.maxDailySeq(prefix);
        return String.format("%s%03d", prefix, (max == null ? 0 : max) + 1);
    }
}
