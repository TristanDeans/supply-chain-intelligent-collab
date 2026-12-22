package org.td.inquiry.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(description = "内部代录报价入参")
public class ManualQuoteRequest {

    private Long supplierId;

    private QuoteSubmitRequest quote;
}
