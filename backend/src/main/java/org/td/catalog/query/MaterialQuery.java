package org.td.catalog.query;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.td.basic.query.BaseQuery;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "物料查询条件")
public class MaterialQuery extends BaseQuery {

    private Long categoryId;

    private String status;
}
