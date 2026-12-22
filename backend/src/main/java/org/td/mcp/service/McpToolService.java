package org.td.mcp.service;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.td.auth.context.LoginUserContext;
import org.td.auth.domain.AuditLog;
import org.td.auth.query.AuditLogQuery;
import org.td.auth.service.IAuditLogService;
import org.td.auth.service.IPermCacheService;
import org.td.basic.util.PageData;
import org.td.catalog.domain.Material;
import org.td.catalog.service.ICategoryService;
import org.td.catalog.service.IMaterialService;
import org.td.demand.domain.ProcurementDemand;
import org.td.demand.query.DemandQuery;
import org.td.demand.service.IDemandService;
import org.td.evaluation.domain.EvaluationRun;
import org.td.evaluation.query.EvaluationQuery;
import org.td.evaluation.service.IEvaluationService;
import org.td.inquiry.domain.Inquiry;
import org.td.inquiry.domain.NotificationLog;
import org.td.inquiry.query.InquiryQuery;
import org.td.inquiry.query.NotificationQuery;
import org.td.inquiry.service.IInquiryService;
import org.td.inquiry.service.INotificationService;
import org.td.inventory.domain.Stock;
import org.td.inventory.domain.StockMovement;
import org.td.inventory.domain.Warehouse;
import org.td.inventory.service.IStockService;
import org.td.inventory.service.IWarehouseService;
import org.td.order.domain.PurchaseOrder;
import org.td.order.query.OrderQuery;
import org.td.order.service.IOrderService;
import org.td.receipt.domain.PoReceipt;
import org.td.receipt.query.ReceiptQuery;
import org.td.receipt.service.IReceiptService;
import org.td.supplier.domain.Supplier;
import org.td.supplier.domain.SupplierApplication;
import org.td.supplier.dto.SupplierDetailVO;
import org.td.supplier.query.SupplierApplicationQuery;
import org.td.supplier.query.SupplierQuery;
import org.td.supplier.service.ISupplierApplyService;
import org.td.supplier.service.ISupplierService;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * 链枢 Java 业务工具的 MCP 注册表。所有工具只读，直接复用 Java 业务服务，
 * 由 MCP 调用上下文中的操作人 ID 做与页面一致的 RBAC 权限校验。
 */
@Service
public class McpToolService {

    private static final Logger log = LoggerFactory.getLogger(McpToolService.class);

    public record ToolDef(String name, String description, Map<String, Object> inputSchema) {
    }

    @Autowired private IStockService stockService;
    @Autowired private IWarehouseService warehouseService;
    @Autowired private IMaterialService materialService;
    @Autowired private ICategoryService categoryService;
    @Autowired private IDemandService demandService;
    @Autowired private ISupplierService supplierService;
    @Autowired private ISupplierApplyService supplierApplyService;
    @Autowired private IInquiryService inquiryService;
    @Autowired private IOrderService orderService;
    @Autowired private IEvaluationService evaluationService;
    @Autowired private IReceiptService receiptService;
    @Autowired private INotificationService notificationService;
    @Autowired private IAuditLogService auditLogService;
    @Autowired private IPermCacheService permCacheService;

    private final Map<String, ToolDef> definitions = new LinkedHashMap<>();
    private final Map<String, String> permissions = new HashMap<>();
    private final Map<String, Function<Map<String, Object>, Object>> handlers = new HashMap<>();

    @PostConstruct
    public void registerTools() {
        register("get_system_overview",
                "获取链枢系统经营总览：需求、询价、采购订单、AI 评估、供应商各状态数量，以及库存三口径合计。适合回答“系统现在整体怎么样”“有哪些待处理”等概览问题。",
                "demand:read", schema(obj()),
                a -> overview());

        register("list_inventory",
                "查询库存三口径。onHand=在库（可用库存），inTransit=在途，pending=待检。可按物料名称/编码关键字、仓库过滤；默认只返回有库存或库存变动的行。",
                "stock:view",
                schema(obj("keyword", prop("string", "物料名称或编码关键字，可空"), "warehouseId", prop("integer", "仓库 ID，可空"), "includeZero", prop("boolean", "是否包含三项都为 0 的库存行，默认 false")),
                        "keyword", "warehouseId", "includeZero"),
                a -> listInventory(a));

        register("list_stock_movements",
                "查询库存流水（最近的库存变动记录），可按物料、仓库过滤。返回变动桶、业务类型、变动数量、变动后余额和时间。",
                "stock:view",
                schema(obj("materialId", prop("integer", "物料 ID，可空"), "warehouseId", prop("integer", "仓库 ID，可空"), "limit", prop("integer", "最多返回条数，默认 10，最大 50")),
                        "materialId", "warehouseId", "limit"),
                a -> listStockMovements(a));

        register("list_demands",
                "分页查询采购需求，可按状态、关键字过滤。状态：DRAFT草稿、PARSED已解析、INQUIRING询价中、EVALUATED待确认、ORDERED已下单、CANCELLED已取消。",
                "demand:read",
                schema(obj("status", prop("string", "需求状态，可空"), "keyword", prop("string", "需求单号/标题关键字，可空"), "limit", prop("integer", "返回条数，默认 10，最大 50")),
                        "status", "keyword", "limit"),
                a -> listDemands(a));

        register("get_demand_detail",
                "按需求 ID 查看采购需求详情，包括原文、状态、交期、收货地址和结构化物料明细。",
                "demand:read",
                schema(obj("demandId", prop("integer", "采购需求 ID")), "demandId"),
                a -> obj("demand", demandService.detail(requiredLong(a, "demandId"))));

        register("list_suppliers",
                "查询供应商列表及评级。可按状态、评级标签、名称/编码关键字过滤。状态：PENDING_REVIEW待审核、ACTIVE启用、REJECTED已驳回、INACTIVE停用、BLACKLIST拉黑；评级标签：NEW新供应商、NORMAL正常。",
                "supplier:read",
                schema(obj("status", prop("string", "供应商状态，可空"), "ratingTag", prop("string", "评级标签 NEW/NORMAL，可空"), "keyword", prop("string", "名称或编码关键字，可空"), "limit", prop("integer", "返回条数，默认 20，最大 100")),
                        "status", "ratingTag", "keyword", "limit"),
                a -> listSuppliers(a));

        register("get_supplier_detail",
                "按供应商 ID 查看详情：基本资料、当前评级、供应产品、资质证书及文件清单。",
                "supplier:read",
                schema(obj("supplierId", prop("integer", "供应商 ID")), "supplierId"),
                a -> supplierDetail(requiredLong(a, "supplierId")));

        register("list_inquiries",
                "查询询价单列表，可按询价状态、需求 ID 过滤。状态：CREATED已创建、SENT已发送、PARTIAL部分回价、READY报价齐全、EVALUATED已评估、APPROVED已确认、TIMEOUT已超时、CANCELLED已取消。",
                "demand:read",
                schema(obj("status", prop("string", "询价状态，可空"), "demandId", prop("integer", "需求 ID，可空"), "limit", prop("integer", "返回条数，默认 10，最大 50")),
                        "status", "demandId", "limit"),
                a -> listInquiries(a));

        register("get_inquiry_detail",
                "按询价单 ID 查看详情：关联需求、受邀供应商、发送/回复状态、已收到的报价数量及明细。",
                "demand:read",
                schema(obj("inquiryId", prop("integer", "询价单 ID")), "inquiryId"),
                a -> obj("inquiry", inquiryService.detail(requiredLong(a, "inquiryId"))));

        register("list_orders",
                "查询采购订单，可按状态、供应商、需求、来源、订单号/供应商关键字过滤。状态：DRAFT草稿、PENDING_APPROVAL待二次确认、APPROVED已审批、SENT已发送待确认、ACCEPTED已接受、SHIPPED已发货、PARTIALLY_RECEIVED部分到货、RECEIVED已收货、CLOSED已关闭、REJECTED已拒绝、EXPIRED已超时作废、NEED_MANUAL需人工处理。来源：SYSTEM AI下单、PHONE电话单、MANUAL手工单。",
                "demand:read",
                schema(obj("status", prop("string", "订单状态，可空"), "supplierId", prop("integer", "供应商 ID，可空"), "demandId", prop("integer", "需求 ID，可空"), "source", prop("string", "来源 SYSTEM/PHONE/MANUAL，可空"), "keyword", prop("string", "订单号或供应商名称关键字，可空"), "limit", prop("integer", "返回条数，默认 10，最大 50")),
                        "status", "supplierId", "demandId", "source", "keyword", "limit"),
                a -> listOrders(a));

        register("get_order_detail",
                "按订单 ID 查看采购订单详情：订单主信息、物料明细、状态时间线、超时替补链和替补建议。",
                "demand:read",
                schema(obj("orderId", prop("integer", "采购订单 ID")), "orderId"),
                a -> obj("order", orderService.detail(requiredLong(a, "orderId"))));

        register("list_evaluations",
                "查询 AI 采购评估运行记录及状态。状态：RUNNING运行中、WAITING_QUOTES等报价、WAITING_HUMAN待人工确认、COMPLETED已完成、FAILED失败、NO_SUPPLIER无合格候选、NEED_MANUAL需人工处理、REJECTED已驳回。",
                "demand:read",
                schema(obj("status", prop("string", "评估状态，可空"), "demandId", prop("integer", "需求 ID，可空"), "limit", prop("integer", "返回条数，默认 10，最大 50")),
                        "status", "demandId", "limit"),
                a -> listEvaluations(a));

        register("get_evaluation_detail",
                "按评估运行 ID 查看详情：运行状态、逐供应商逐维度得分与理由、推荐结果、风险提示、报告原文、执行日志和订单草稿。适合回答“为什么推荐这家供应商”“某次比选得分如何”。",
                "demand:read",
                schema(obj("runId", prop("integer", "评估运行 ID")), "runId"),
                a -> obj("evaluation", evaluationService.detail(requiredLong(a, "runId"))));

        register("list_my_todos",
                "查看当前登录操作人的采购待办，例如待二次确认订单、超时未确认需电话催办、可发送替补的订单。",
                "demand:read", schema(obj()), a -> obj("todos", orderService.todos()));

        register("list_notifications",
                "查询邮件/通知记录，可按业务类型、发送状态过滤。bizType：INQUIRY_SEND询价邀请、PO_SEND订单邮件、PO_REMIND订单提醒；status：PENDING待发送、SENT成功、FAILED失败。",
                "demand:read",
                schema(obj("bizType", prop("string", "通知业务类型，可空"), "status", prop("string", "发送状态，可空"), "limit", prop("integer", "返回条数，默认 10，最大 50")),
                        "bizType", "status", "limit"),
                a -> listNotifications(a));

        register("list_audit_logs",
                "查询系统操作审计日志。可按操作动作、资源类型、资源 ID、操作人、起止时间过滤，时间格式 yyyy-MM-dd HH:mm:ss。需要 audit:view 权限。",
                "audit:view",
                schema(obj("action", prop("string", "动作，可空"), "resourceType", prop("string", "资源类型，可空"), "resourceId", prop("string", "资源 ID，可空"), "username", prop("string", "操作人用户名，可空"), "startTime", prop("string", "开始时间，可空"), "endTime", prop("string", "结束时间，可空"), "limit", prop("integer", "返回条数，默认 20，最大 100")),
                        "action", "resourceType", "resourceId", "username", "startTime", "endTime", "limit"),
                a -> listAuditLogs(a));

        register("list_warehouses",
                "查看所有启用中的仓库（仓库 ID、编码、名称、地址、联系人）。",
                "stock:view", schema(obj()), a -> obj("warehouses", warehouseService.loadActive()));

        register("list_catalog",
                "查看品类树与物料主档，可按物料名称、编码、规格关键字过滤。用于回答系统里有哪些物料、品类、物料编码/单位等问题。",
                "demand:read",
                schema(obj("keyword", prop("string", "物料名称/编码/规格关键字，可空")), "keyword"),
                a -> catalog(optStr(a, "keyword")));

        register("list_receipts",
                "查询到货验收单，可按采购订单 ID、验收状态过滤。状态：CREATED待检、INSPECTING检验中、PASSED合格、PARTIAL_PASS部分合格、REJECTED不合格、STOCKED已入库。",
                "receipt:confirm",
                schema(obj("poId", prop("integer", "采购订单 ID，可空"), "status", prop("string", "到货单状态，可空"), "limit", prop("integer", "返回条数，默认 10，最大 50")),
                        "poId", "status", "limit"),
                a -> listReceipts(a));

        register("get_receipt_detail",
                "按到货单 ID 查看验收详情：到货单、订单、各行实收/合格/不合格数量与原因。",
                "receipt:confirm",
                schema(obj("receiptId", prop("integer", "到货单 ID")), "receiptId"),
                a -> obj("receipt", receiptService.detail(requiredLong(a, "receiptId"))));

        register("list_supplier_applications",
                "查询供应商入驻/注册申请审核列表。状态：PENDING待审核、APPROVED已通过、REJECTED已驳回。需要供应商审核权限。",
                "supplier:audit",
                schema(obj("status", prop("string", "申请状态，可空"), "supplierId", prop("integer", "供应商 ID，可空"), "limit", prop("integer", "返回条数，默认 10，最大 50")),
                        "status", "supplierId", "limit"),
                a -> listSupplierApplications(a));
    }

    public List<ToolDef> listTools() {
        return new ArrayList<>(definitions.values());
    }

    public Object call(String name, Map<String, Object> arguments) {
        ToolDef definition = definitions.get(name);
        if (definition == null) {
            throw new McpToolException("未知的 MCP 工具：" + name);
        }
        Long operatorId = LoginUserContext.currentUserId();
        if (operatorId == null) {
            throw new McpToolException("缺少操作人身份，无法调用系统工具");
        }
        String requiredPerm = permissions.get(name);
        try {
            Set<String> codes = permCacheService.permCodesOf(operatorId);
            if (codes == null || !codes.contains(requiredPerm)) {
                throw new McpToolException("当前账号没有权限执行该查询（需要权限：" + requiredPerm + "）");
            }
        } catch (McpToolException e) {
            throw e;
        } catch (Exception e) {
            log.warn("MCP 工具权限校验失败 name={} operator={}：{}", name, operatorId, e.getMessage());
            throw new McpToolException("权限校验失败，请稍后重试");
        }
        try {
            return handlers.get(name).apply(arguments == null ? Collections.emptyMap() : arguments);
        } catch (McpToolException e) {
            throw e;
        } catch (Exception e) {
            log.warn("MCP 工具查询失败 name={} operator={}：{}", name, operatorId, e.getMessage());
            String message = e.getMessage();
            if (message == null || message.isBlank() || message.length() > 200) {
                message = "查询未成功，记录可能不存在或暂时不可用";
            }
            throw new McpToolException(message);
        }
    }

    // ===================== 工具实现 =====================

    private Object overview() {
        PageData<ProcurementDemand> demands = demandService.queryPage(baseDemandQuery(null, 500));
        PageData<Inquiry> inquiries = inquiryService.queryPage(baseInquiryQuery(null, null, 500));
        PageData<PurchaseOrder> orders = orderService.queryPage(baseOrderQuery(null, null, null, null, null, null, 500));
        PageData<EvaluationRun> runs = evaluationService.queryPage(baseEvaluationQuery(null, null, 500));
        PageData<Supplier> suppliers = supplierService.queryPage(baseSupplierQuery(null, null, null, 500));
        List<Stock> stocks = stockService.listStock(null, null);

        BigDecimal onHand = BigDecimal.ZERO;
        BigDecimal inTransit = BigDecimal.ZERO;
        BigDecimal pending = BigDecimal.ZERO;
        int positiveStockKinds = 0;
        for (Stock row : stocks) {
            onHand = onHand.add(nz(row.getOnHand()));
            inTransit = inTransit.add(nz(row.getInTransit()));
            pending = pending.add(nz(row.getPending()));
            if (nz(row.getOnHand()).signum() > 0) {
                positiveStockKinds++;
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("generatedAt", LocalDateTime.now().withNano(0).toString());
        // 调用方已通过 demand:read；供应商、库存概览再按各自权限裁剪，避免低权限角色看到越权聚合数据。
        Set<String> codes = permCacheService.permCodesOf(LoginUserContext.currentUserId());
        result.put("demands", pageSummary(demands, ProcurementDemand::getStatus));
        result.put("inquiries", pageSummary(inquiries, Inquiry::getStatus));
        result.put("orders", pageSummary(orders, PurchaseOrder::getStatus));
        result.put("evaluations", pageSummary(runs, EvaluationRun::getStatus));
        if (codes.contains("supplier:read")) {
            result.put("suppliers", pageSummary(suppliers, Supplier::getStatus));
        }
        if (codes.contains("stock:view")) {
            result.put("inventory", obj(
                    "materialKindsWithOnHand", positiveStockKinds,
                    "totalOnHand", onHand,
                    "totalInTransit", inTransit,
                    "totalPending", pending));
        }
        return obj("overview", result);
    }

    private Object listInventory(Map<String, Object> a) {
        List<Stock> rows = stockService.listStock(optStr(a, "keyword"), optLong(a, "warehouseId"));
        boolean includeZero = optBool(a, "includeZero", false);
        List<Map<String, Object>> items = new ArrayList<>();
        BigDecimal sumOnHand = BigDecimal.ZERO;
        BigDecimal sumTransit = BigDecimal.ZERO;
        BigDecimal sumPending = BigDecimal.ZERO;
        for (Stock row : rows) {
            BigDecimal onHand = nz(row.getOnHand());
            BigDecimal transit = nz(row.getInTransit());
            BigDecimal pending = nz(row.getPending());
            BigDecimal total = onHand.add(transit).add(pending);
            if (!includeZero && total.signum() == 0) {
                continue;
            }
            sumOnHand = sumOnHand.add(onHand);
            sumTransit = sumTransit.add(transit);
            sumPending = sumPending.add(pending);
            items.add(obj(
                    "materialId", row.getMaterialId(),
                    "materialName", row.getMaterialName(),
                    "warehouseId", row.getWarehouseId(),
                    "warehouseName", row.getWarehouseName(),
                    "onHand", onHand,
                    "inTransit", transit,
                    "pending", pending,
                    "total", total,
                    "updatedAt", row.getUpdatedAt()));
        }
        return obj("count", items.size(),
                "totals", obj("onHand", sumOnHand, "inTransit", sumTransit, "pending", sumPending),
                "items", items);
    }

    private Object listStockMovements(Map<String, Object> a) {
        int limit = limit(a, 10, 50);
        List<StockMovement> rows = stockService.listMovements(optLong(a, "materialId"), optLong(a, "warehouseId"), limit);
        List<Map<String, Object>> items = new ArrayList<>();
        for (StockMovement row : rows) {
            items.add(obj(
                    "materialId", row.getMaterialId(),
                    "materialName", row.getMaterialName(),
                    "warehouseId", row.getWarehouseId(),
                    "bucket", row.getStockBucket(),
                    "bizType", row.getBizType(),
                    "sourceType", row.getSourceType(),
                    "sourceId", row.getSourceId(),
                    "qtyChange", row.getQtyChange(),
                    "balanceAfter", row.getBalanceAfter(),
                    "remark", row.getRemark(),
                    "createdAt", row.getCreatedAt()));
        }
        return obj("count", items.size(), "items", items);
    }

    private Object listDemands(Map<String, Object> a) {
        DemandQuery query = baseDemandQuery(optStr(a, "status"), limit(a, 10, 50));
        query.setKeyword(optStr(a, "keyword"));
        PageData<ProcurementDemand> page = demandService.queryPage(query);
        List<Map<String, Object>> items = new ArrayList<>();
        for (ProcurementDemand d : nzList(page.getDatas())) {
            items.add(obj(
                    "id", d.getId(),
                    "demandNo", d.getDemandNo(),
                    "title", d.getTitle(),
                    "status", d.getStatus(),
                    "rawText", truncate(d.getRawText(), 500),
                    "deliveryAddress", d.getDeliveryAddress(),
                    "expectedDeliveryDate", d.getExpectedDeliveryDate(),
                    "requestedBy", d.getRequestedBy(),
                    "createdAt", d.getCreatedAt()));
        }
        return obj("total", page.getTotal(), "count", items.size(), "items", items);
    }

    private Object listSuppliers(Map<String, Object> a) {
        SupplierQuery query = baseSupplierQuery(optStr(a, "status"), optStr(a, "ratingTag"), optStr(a, "keyword"), limit(a, 20, 100));
        PageData<Supplier> page = supplierService.queryPage(query);
        List<Map<String, Object>> items = new ArrayList<>();
        for (Supplier s : nzList(page.getDatas())) {
            items.add(obj(
                    "id", s.getId(),
                    "code", s.getCode(),
                    "name", s.getName(),
                    "status", s.getStatus(),
                    "ratingTotal", s.getRatingTotal(),
                    "ratingTag", s.getRatingTag(),
                    "province", s.getProvince(),
                    "city", s.getCity(),
                    "contactName", s.getContactName(),
                    "contactPhone", s.getContactPhone(),
                    "contactEmail", s.getContactEmail(),
                    "approvedAt", s.getApprovedAt()));
        }
        return obj("total", page.getTotal(), "count", items.size(), "items", items);
    }

    private Object supplierDetail(Long supplierId) {
        SupplierDetailVO detail = supplierService.detail(supplierId);
        List<Map<String, Object>> docs = new ArrayList<>();
        if (detail.getDocuments() != null) {
            for (SupplierDetailVO.DocumentVO doc : detail.getDocuments()) {
                docs.add(obj("qualificationId", doc.getQualificationId(), "docType", doc.getDocType(),
                        "filename", doc.getOriginalFilename(), "fileSize", doc.getFileSize()));
            }
        }
        return obj("supplier", detail.getSupplier(), "latestRating", detail.getLatestRating(),
                "products", detail.getProducts(), "qualifications", detail.getQualifications(), "documents", docs);
    }

    private Object listInquiries(Map<String, Object> a) {
        InquiryQuery query = baseInquiryQuery(optStr(a, "status"), optLong(a, "demandId"), limit(a, 10, 50));
        PageData<Inquiry> page = inquiryService.queryPage(query);
        List<Map<String, Object>> items = new ArrayList<>();
        for (Inquiry inq : nzList(page.getDatas())) {
            items.add(obj(
                    "id", inq.getId(),
                    "inquiryNo", inq.getInquiryNo(),
                    "demandId", inq.getDemandId(),
                    "status", inq.getStatus(),
                    "deadline", inq.getDeadline(),
                    "sentAt", inq.getSentAt(),
                    "closedAt", inq.getClosedAt(),
                    "createdAt", inq.getCreatedAt()));
        }
        return obj("total", page.getTotal(), "count", items.size(), "items", items);
    }

    private Object listOrders(Map<String, Object> a) {
        OrderQuery query = baseOrderQuery(optStr(a, "status"), optLong(a, "supplierId"), optLong(a, "demandId"),
                optStr(a, "source"), optStr(a, "keyword"), null, limit(a, 10, 50));
        PageData<PurchaseOrder> page = orderService.queryPage(query);
        List<Map<String, Object>> items = new ArrayList<>();
        for (PurchaseOrder o : nzList(page.getDatas())) {
            items.add(obj(
                    "id", o.getId(),
                    "poNo", o.getPoNo(),
                    "supplierId", o.getSupplierId(),
                    "supplierName", o.getSupplierName(),
                    "demandId", o.getDemandId(),
                    "evaluationRunId", o.getEvaluationRunId(),
                    "source", o.getSource(),
                    "status", o.getStatus(),
                    "totalAmount", o.getTotalAmount(),
                    "currency", o.getCurrency(),
                    "expectedDeliveryDate", o.getExpectedDeliveryDate(),
                    "confirmDeadline", o.getConfirmDeadline(),
                    "sentAt", o.getSentAt(),
                    "acceptedAt", o.getAcceptedAt(),
                    "rejectReason", o.getRejectReason(),
                    "previousPoId", o.getPreviousPoId(),
                    "fallbackRank", o.getFallbackRank(),
                    "createdAt", o.getCreatedAt(),
                    "updatedAt", o.getUpdatedAt()));
        }
        return obj("total", page.getTotal(), "count", items.size(), "items", items);
    }

    private Object listEvaluations(Map<String, Object> a) {
        EvaluationQuery query = baseEvaluationQuery(optStr(a, "status"), optLong(a, "demandId"), limit(a, 10, 50));
        PageData<EvaluationRun> page = evaluationService.queryPage(query);
        List<Map<String, Object>> items = new ArrayList<>();
        for (EvaluationRun run : nzList(page.getDatas())) {
            items.add(obj(
                    "id", run.getId(),
                    "demandId", run.getDemandId(),
                    "demandNo", run.getDemandNo(),
                    "demandTitle", run.getDemandTitle(),
                    "threadId", run.getThreadId(),
                    "status", run.getStatus(),
                    "errorCode", run.getErrorCode(),
                    "errorMsg", run.getErrorMsg(),
                    "tokenUsage", run.getTokenUsage(),
                    "startedAt", run.getStartedAt(),
                    "finishedAt", run.getFinishedAt(),
                    "createdAt", run.getCreatedAt()));
        }
        return obj("total", page.getTotal(), "count", items.size(), "items", items);
    }

    private Object listNotifications(Map<String, Object> a) {
        NotificationQuery query = new NotificationQuery();
        query.setBizType(optStr(a, "bizType"));
        query.setStatus(optStr(a, "status"));
        query.setCurrentPage(1);
        query.setPageSize(limit(a, 10, 50));
        PageData<NotificationLog> page = notificationService.queryPage(query);
        List<Map<String, Object>> items = new ArrayList<>();
        for (NotificationLog n : nzList(page.getDatas())) {
            items.add(obj(
                    "id", n.getId(),
                    "bizType", n.getBizType(),
                    "bizId", n.getBizId(),
                    "channel", n.getChannel(),
                    "recipient", n.getRecipient(),
                    "subject", n.getSubject(),
                    "status", n.getStatus(),
                    "retryCount", n.getRetryCount(),
                    "errorMsg", n.getErrorMsg(),
                    "sentAt", n.getSentAt(),
                    "createdAt", n.getCreatedAt()));
        }
        return obj("total", page.getTotal(), "count", items.size(), "items", items);
    }

    private Object listAuditLogs(Map<String, Object> a) {
        AuditLogQuery query = new AuditLogQuery();
        query.setAction(optStr(a, "action"));
        query.setResourceType(optStr(a, "resourceType"));
        query.setResourceId(optStr(a, "resourceId"));
        query.setUsername(optStr(a, "username"));
        query.setStartTime(optStr(a, "startTime"));
        query.setEndTime(optStr(a, "endTime"));
        query.setCurrentPage(1);
        query.setPageSize(limit(a, 20, 100));
        PageData<AuditLog> page = auditLogService.queryPage(query);
        List<Map<String, Object>> items = new ArrayList<>();
        for (AuditLog l : nzList(page.getDatas())) {
            items.add(obj(
                    "id", l.getId(),
                    "username", l.getUsername(),
                    "userId", l.getUserId(),
                    "action", l.getAction(),
                    "resourceType", l.getResourceType(),
                    "resourceId", l.getResourceId(),
                    "detail", truncate(l.getDetail(), 600),
                    "createdAt", l.getCreatedAt()));
        }
        return obj("total", page.getTotal(), "count", items.size(), "items", items);
    }

    private Object catalog(String keyword) {
        List<Material> materials = materialService.loadActive();
        List<Map<String, Object>> items = new ArrayList<>();
        String kw = keyword == null ? null : keyword.toLowerCase();
        for (Material m : nzList(materials)) {
            if (kw != null && !kw.isBlank()) {
                String haystack = (String.valueOf(m.getName()) + " " + String.valueOf(m.getCode()) + " " + String.valueOf(m.getSpec())).toLowerCase();
                if (!haystack.contains(kw)) {
                    continue;
                }
            }
            items.add(obj("id", m.getId(), "code", m.getCode(), "name", m.getName(), "spec", m.getSpec(),
                    "categoryId", m.getCategoryId(), "unit", m.getUnit(), "status", m.getStatus()));
        }
        return obj("categories", categoryService.tree(), "materialCount", items.size(), "materials", items);
    }

    private Object listReceipts(Map<String, Object> a) {
        ReceiptQuery query = new ReceiptQuery();
        query.setPoId(optLong(a, "poId"));
        query.setStatus(optStr(a, "status"));
        query.setCurrentPage(1);
        query.setPageSize(limit(a, 10, 50));
        PageData<PoReceipt> page = receiptService.queryPage(query);
        List<Map<String, Object>> items = new ArrayList<>();
        for (PoReceipt r : nzList(page.getDatas())) {
            items.add(obj(
                    "id", r.getId(),
                    "receiptNo", r.getReceiptNo(),
                    "poId", r.getPoId(),
                    "poNo", r.getPoNo(),
                    "supplierName", r.getSupplierName(),
                    "arrivalAt", r.getArrivalAt(),
                    "status", r.getStatus(),
                    "remark", r.getRemark(),
                    "createdAt", r.getCreatedAt()));
        }
        return obj("total", page.getTotal(), "count", items.size(), "items", items);
    }

    private Object listSupplierApplications(Map<String, Object> a) {
        SupplierApplicationQuery query = new SupplierApplicationQuery();
        query.setStatus(optStr(a, "status"));
        query.setSupplierId(optLong(a, "supplierId"));
        query.setCurrentPage(1);
        query.setPageSize(limit(a, 10, 50));
        PageData<SupplierApplication> page = supplierApplyService.queryPage(query);
        List<Map<String, Object>> items = new ArrayList<>();
        for (SupplierApplication app : nzList(page.getDatas())) {
            items.add(obj(
                    "id", app.getId(),
                    "supplierId", app.getSupplierId(),
                    "applicantName", app.getApplicantName(),
                    "status", app.getStatus(),
                    "reviewerId", app.getReviewerId(),
                    "reviewComment", app.getReviewComment(),
                    "reviewedAt", app.getReviewedAt(),
                    "createdAt", app.getCreatedAt()));
        }
        return obj("total", page.getTotal(), "count", items.size(), "items", items);
    }

    // ===================== 查询与参数辅助 =====================

    private DemandQuery baseDemandQuery(String status, int pageSize) {
        DemandQuery query = new DemandQuery();
        query.setStatus(status);
        query.setCurrentPage(1);
        query.setPageSize(pageSize);
        return query;
    }

    private SupplierQuery baseSupplierQuery(String status, String ratingTag, String keyword, int pageSize) {
        SupplierQuery query = new SupplierQuery();
        query.setStatus(status);
        query.setRatingTag(ratingTag);
        query.setKeyword(keyword);
        query.setCurrentPage(1);
        query.setPageSize(pageSize);
        return query;
    }

    private InquiryQuery baseInquiryQuery(String status, Long demandId, int pageSize) {
        InquiryQuery query = new InquiryQuery();
        query.setStatus(status);
        query.setDemandId(demandId);
        query.setCurrentPage(1);
        query.setPageSize(pageSize);
        return query;
    }

    private OrderQuery baseOrderQuery(String status, Long supplierId, Long demandId, String source, String keyword,
                                      Boolean todoOnly, int pageSize) {
        OrderQuery query = new OrderQuery();
        query.setStatus(status);
        query.setSupplierId(supplierId);
        query.setDemandId(demandId);
        query.setSource(source);
        query.setKeyword(keyword);
        query.setTodoOnly(todoOnly);
        query.setCurrentPage(1);
        query.setPageSize(pageSize);
        return query;
    }

    private EvaluationQuery baseEvaluationQuery(String status, Long demandId, int pageSize) {
        EvaluationQuery query = new EvaluationQuery();
        query.setStatus(status);
        query.setDemandId(demandId);
        query.setCurrentPage(1);
        query.setPageSize(pageSize);
        return query;
    }

    private <T> Map<String, Object> pageSummary(PageData<T> page, Function<T, String> statusGetter) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (T row : nzList(page.getDatas())) {
            String status = statusGetter.apply(row);
            String key = status == null || status.isBlank() ? "UNKNOWN" : status;
            counts.merge(key, 1, Integer::sum);
        }
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("total", page.getTotal());
        summary.put("byStatus", counts);
        return summary;
    }

    private void register(String name, String description, String permission, Map<String, Object> inputSchema,
                          Function<Map<String, Object>, Object> handler) {
        definitions.put(name, new ToolDef(name, description, inputSchema));
        permissions.put(name, permission);
        handlers.put(name, handler);
    }

    private static Map<String, Object> schema(Map<String, Object> properties, String... required) {
        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "object");
        schema.put("properties", properties);
        if (required != null && required.length > 0) {
            schema.put("required", List.of(required));
        }
        schema.put("additionalProperties", false);
        return schema;
    }

    private static Map<String, Object> prop(String type, String description) {
        return obj("type", type, "description", description);
    }

    private static Map<String, Object> obj(Object... keyValues) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i + 1 < keyValues.length; i += 2) {
            map.put(String.valueOf(keyValues[i]), keyValues[i + 1]);
        }
        return map;
    }

    private static String optStr(Map<String, Object> a, String key) {
        Object value = a.get(key);
        if (value == null) {
            return null;
        }
        String text = String.valueOf(value).trim();
        return text.isEmpty() ? null : text;
    }

    private static Long optLong(Map<String, Object> a, String key) {
        Object value = a.get(key);
        if (value == null || String.valueOf(value).isBlank()) {
            return null;
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        try {
            return Long.parseLong(String.valueOf(value).trim());
        } catch (NumberFormatException e) {
            throw new McpToolException("参数 " + key + " 必须是整数");
        }
    }

    private static Long requiredLong(Map<String, Object> a, String key) {
        Long value = optLong(a, key);
        if (value == null) {
            throw new McpToolException("缺少必填参数：" + key);
        }
        return value;
    }

    private static boolean optBool(Map<String, Object> a, String key, boolean defaultValue) {
        Object value = a.get(key);
        if (value == null) {
            return defaultValue;
        }
        if (value instanceof Boolean b) {
            return b;
        }
        return Boolean.parseBoolean(String.valueOf(value).trim());
    }

    private static int limit(Map<String, Object> a, int defaultValue, int max) {
        Long value = optLong(a, "limit");
        if (value == null) {
            return defaultValue;
        }
        return (int) Math.max(1, Math.min(value, max));
    }

    private static BigDecimal nz(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private static <T> List<T> nzList(List<T> rows) {
        return rows == null ? Collections.emptyList() : rows;
    }

    private static String truncate(String value, int max) {
        if (value == null || value.length() <= max) {
            return value;
        }
        return value.substring(0, max) + "…";
    }
}
