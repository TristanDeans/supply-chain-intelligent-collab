package org.td.demand.service.Impl;

import cn.hutool.core.util.IdUtil;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.td.auth.context.LoginUserContext;
import org.td.auth.service.IAuditLogService;
import org.td.basic.util.PageData;
import org.td.demand.domain.DemandItem;
import org.td.demand.domain.ProcurementDemand;
import org.td.demand.dto.DemandParseVO;
import org.td.demand.dto.DemandSaveRequest;
import org.td.demand.mapper.DemandItemMapper;
import org.td.demand.mapper.ProcurementDemandMapper;
import org.td.demand.query.DemandQuery;
import org.td.demand.service.IDemandService;
import org.td.integration.client.AiClient;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class DemandServiceImpl implements IDemandService {

    private static final Set<String> EDITABLE_STATUS = Set.of("DRAFT", "PARSED");

    @Autowired
    private ProcurementDemandMapper demandMapper;

    @Autowired
    private DemandItemMapper demandItemMapper;

    @Autowired
    private AiClient aiClient;

    @Autowired
    private IAuditLogService auditLogService;

    @Override
    public PageData<ProcurementDemand> queryPage(DemandQuery query) {
        Integer total = demandMapper.queryCount(query);
        if (total == null || total == 0) {
            return new PageData<>();
        }
        return new PageData<>(total, demandMapper.queryData(query));
    }

    @Override
    public ProcurementDemand detail(Long id) {
        ProcurementDemand demand = loadDemand(id);
        demand.setItems(demandItemMapper.listByDemandId(id));
        return demand;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(DemandSaveRequest request) {
        boolean noText = request.getRawText() == null || request.getRawText().isBlank();
        boolean noItems = request.getItems() == null || request.getItems().isEmpty();
        if (noText && noItems) {
            throw new IllegalArgumentException("需求原文和明细至少填写一项");
        }
        ProcurementDemand demand = new ProcurementDemand();
        demand.setId(IdUtil.getSnowflakeNextId());
        demand.setDemandNo(nextDemandNo());
        demand.setTitle(blankToDefault(request.getTitle(), defaultTitle(request)));
        demand.setRawText(request.getRawText());
        demand.setStatus("DRAFT");
        demand.setDeliveryAddress(request.getDeliveryAddress());
        demand.setExpectedDeliveryDate(request.getExpectedDeliveryDate());
        demand.setRequestedBy(LoginUserContext.currentUserId());
        demandMapper.save(demand);
        replaceItems(demand.getId(), request.getItems());

        Map<String, Object> trace = new LinkedHashMap<>();
        trace.put("demandNo", demand.getDemandNo());
        auditLogService.record("DEMAND_CREATE", "procurement_demand", demand.getId(), trace);
        return demand.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, DemandSaveRequest request) {
        ProcurementDemand demand = loadDemand(id);
        if (!EDITABLE_STATUS.contains(demand.getStatus())) {
            throw new RuntimeException("当前状态不允许修改：" + demand.getStatus());
        }
        demand.setTitle(blankToDefault(request.getTitle(), demand.getTitle()));
        demand.setRawText(request.getRawText());
        demand.setDeliveryAddress(request.getDeliveryAddress());
        demand.setExpectedDeliveryDate(request.getExpectedDeliveryDate());
        demandMapper.update(demand);
        if (request.getItems() != null) {
            replaceItems(id, request.getItems());
        }
        auditLogService.record("DEMAND_UPDATE", "procurement_demand", id, null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void replaceItems(Long id, List<DemandItem> items) {
        demandItemMapper.deleteByDemandId(id);
        if (items == null || items.isEmpty()) {
            return;
        }
        int lineNo = 1;
        for (DemandItem item : items) {
            if (item.getMaterialName() == null || item.getMaterialName().isBlank()) {
                throw new IllegalArgumentException("第 " + lineNo + " 行物料名称必填");
            }
            if (item.getQuantity() == null || item.getQuantity().signum() <= 0) {
                throw new IllegalArgumentException("第 " + lineNo + " 行数量必须大于 0");
            }
            item.setId(item.getId() == null ? IdUtil.getSnowflakeNextId() : item.getId());
            item.setDemandId(id);
            item.setLineNo(lineNo++);
            item.setUnit(blankToDefault(item.getUnit(), "个"));
            demandItemMapper.save(item);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DemandParseVO parse(Long id) {
        ProcurementDemand demand = loadDemand(id);
        if (!EDITABLE_STATUS.contains(demand.getStatus())) {
            throw new RuntimeException("当前状态不允许解析：" + demand.getStatus());
        }
        if (demand.getRawText() == null || demand.getRawText().isBlank()) {
            throw new IllegalArgumentException("请先填写需求原文再让 AI 解析");
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("demand_id", id);
        payload.put("title", demand.getTitle());
        payload.put("raw_text", demand.getRawText());
        payload.put("delivery_address", demand.getDeliveryAddress());
        payload.put("expected_delivery_date",
                demand.getExpectedDeliveryDate() == null ? null : demand.getExpectedDeliveryDate().toString());
        payload.put("operator_id", LoginUserContext.currentUserId());

        JsonNode data = aiClient.demandParse(payload);
        List<DemandItem> items = toItems(data.path("items"));

        demand.setStructured(data.toString());
        if (items.isEmpty()) {
            demand.setStatus("DRAFT");
        } else {
            demand.setStatus("PARSED");
            replaceItems(id, items);
        }
        demandMapper.update(demand);

        DemandParseVO vo = new DemandParseVO();
        vo.setItems(items);
        vo.setNeedClarification(data.path("need_clarification").asBoolean(items.isEmpty()));
        vo.setQuestions(toStringList(data.path("questions")));
        vo.setSummary(data.path("summary").asText(null));
        vo.setSource(data.path("source").asText(null));
        vo.setStatus(demand.getStatus());

        Map<String, Object> trace = new LinkedHashMap<>();
        trace.put("itemCount", items.size());
        trace.put("needClarification", vo.getNeedClarification());
        auditLogService.record("DEMAND_PARSE", "procurement_demand", id, trace);
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancel(Long id) {
        ProcurementDemand demand = loadDemand(id);
        if (!EDITABLE_STATUS.contains(demand.getStatus())) {
            throw new RuntimeException("只有未进入询价的需求可以取消");
        }
        demand.setStatus("CANCELLED");
        demandMapper.update(demand);
        auditLogService.record("DEMAND_CANCEL", "procurement_demand", id, null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        ProcurementDemand demand = loadDemand(id);
        if (!"DRAFT".equals(demand.getStatus())) {
            throw new RuntimeException("只有草稿可以删除");
        }
        demandMapper.remove(id);
        auditLogService.record("DEMAND_DELETE", "procurement_demand", id, null);
    }

    private ProcurementDemand loadDemand(Long id) {
        ProcurementDemand demand = demandMapper.loadById(id);
        if (demand == null) {
            throw new RuntimeException("需求不存在");
        }
        return demand;
    }

    private String nextDemandNo() {
        String prefix = "REQ-" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) + "-";
        Integer max = demandMapper.maxDailySeq(prefix);
        return String.format("%s%03d", prefix, (max == null ? 0 : max) + 1);
    }

    private String defaultTitle(DemandSaveRequest request) {
        if (request.getRawText() != null && !request.getRawText().isBlank()) {
            String text = request.getRawText().trim();
            return text.length() > 30 ? text.substring(0, 30) : text;
        }
        return request.getItems().get(0).getMaterialName() + "等采购";
    }

    private List<DemandItem> toItems(JsonNode nodes) {
        List<DemandItem> items = new ArrayList<>();
        if (nodes == null || !nodes.isArray()) {
            return items;
        }
        for (JsonNode node : nodes) {
            String name = node.path("material_name").asText(null);
            String quantityText = node.path("quantity").asText(null);
            if (name == null || name.isBlank() || quantityText == null) {
                continue;
            }
            DemandItem item = new DemandItem();
            item.setMaterialName(name.trim());
            item.setSpec(node.path("spec").asText(null));
            try {
                item.setQuantity(new BigDecimal(quantityText));
            } catch (NumberFormatException e) {
                continue;
            }
            if (item.getQuantity().signum() <= 0) {
                continue;
            }
            item.setUnit(blankToDefault(node.path("unit").asText(null), "个"));
            String price = node.path("target_price").asText(null);
            if (price != null && !price.isBlank()) {
                try {
                    item.setTargetPrice(new BigDecimal(price));
                } catch (NumberFormatException ignored) {
                    // 价格解析失败就留空，不影响明细
                }
            }
            String date = node.path("expected_delivery_date").asText(null);
            if (date != null && !date.isBlank()) {
                try {
                    item.setExpectedDeliveryDate(LocalDate.parse(date));
                } catch (DateTimeParseException ignored) {
                    // 日期格式异常留空
                }
            }
            items.add(item);
        }
        return items;
    }

    private List<String> toStringList(JsonNode nodes) {
        List<String> values = new ArrayList<>();
        if (nodes != null && nodes.isArray()) {
            for (JsonNode node : nodes) {
                String text = node.asText(null);
                if (text != null && !text.isBlank()) {
                    values.add(text);
                }
            }
        }
        return values;
    }

    private String blankToDefault(String value, String defaultValue) {
        return value == null || value.isBlank() ? defaultValue : value;
    }
}
