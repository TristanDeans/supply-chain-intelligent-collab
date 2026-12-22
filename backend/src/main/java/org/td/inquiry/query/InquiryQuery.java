package org.td.inquiry.query;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.td.basic.query.BaseQuery;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "询价查询条件")
public class InquiryQuery extends BaseQuery {

    private String status;

    private Long demandId;
}
