package org.td.order.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Schema(description = "订单时间线的一条记录")
public class OrderTimelineItem {

    private String action;

    private String actionText;

    private String detail;

    private String username;

    private LocalDateTime createdAt;
}
