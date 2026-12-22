package org.td.order.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Data
@Schema(description = "代录/手工创建订单入参")
public class OrderCreateRequest {

    private Long supplierId;

    private Long demandId;

    private Long warehouseId;

    @Schema(description = "PHONE（电话单，直接生效）/ MANUAL（手工草稿）")
    private String source = "PHONE";

    private String paymentTerms;

    private LocalDate expectedDeliveryDate;

    @Schema(description = "收货地址（可空，默认取仓库地址）")
    private String deliveryAddress;

    private List<OrderItemRequest> items = new ArrayList<>();
}
