package org.td.order.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.td.order.domain.PoItem;
import org.td.order.domain.PurchaseOrder;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Data
@Schema(description = "订单详情：明细 + 时间线 + 替补链 + 替补建议")
public class OrderDetailVO {

    private PurchaseOrder order;

    private List<PoItem> items = new ArrayList<>();

    private List<OrderTimelineItem> timeline = new ArrayList<>();

    @Schema(description = "替补链：原单 → 替补 1 → 替补 2")
    private List<Map<String, Object>> chain = new ArrayList<>();

    @Schema(description = "超时后可发的替补建议")
    private Map<String, Object> fallbackSuggestion = new LinkedHashMap<>();
}
