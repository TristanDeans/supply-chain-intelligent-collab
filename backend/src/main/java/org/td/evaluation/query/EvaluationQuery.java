package org.td.evaluation.query;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.td.basic.query.BaseQuery;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "评估运行分页查询")
public class EvaluationQuery extends BaseQuery {

    private Long demandId;

    @Schema(description = "RUNNING/WAITING_QUOTES/WAITING_HUMAN/COMPLETED/FAILED 等")
    private String status;
}
