package org.td.demand.query;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.td.basic.query.BaseQuery;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "需求查询条件")
public class DemandQuery extends BaseQuery {

    private String status;

    private Long requestedBy;
}
