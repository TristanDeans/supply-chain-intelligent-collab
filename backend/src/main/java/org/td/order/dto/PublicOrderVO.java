package org.td.order.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.td.order.domain.PoItem;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@Schema(description = "订单公开页（免登录）")
public class PublicOrderVO {

    private String poNo;

    private String status;

    private String supplierName;

    private BigDecimal totalAmount;

    private String paymentTerms;

    private LocalDate expectedDeliveryDate;

    private String shipToAddress;

    private LocalDateTime confirmDeadline;

    @Schema(description = "是否已过确认截止")
    private Boolean expired;

    @Schema(description = "当前是否可以接受/拒绝/改期")
    private Boolean canConfirm;

    private String rejectReason;

    private String closeReason;

    private List<PoItem> items = new ArrayList<>();
}
