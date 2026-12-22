package org.td.inventory.query;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.td.basic.query.BaseQuery;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "仓库查询条件")
public class WarehouseQuery extends BaseQuery {

    private String status;
}
