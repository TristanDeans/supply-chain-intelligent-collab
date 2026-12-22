package org.td.inquiry.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

@Data
@Schema(description = "创建询价入参")
public class InquiryCreateRequest {

    private Long demandId;

    @Schema(description = "被邀供应商 ID 列表")
    private List<Long> supplierIds;

    @Schema(description = "报价截止小时数，默认 72")
    private Integer deadlineHours;
}
