package org.td.supplier.query;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.td.basic.query.BaseQuery;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "供应商查询条件")
public class SupplierQuery extends BaseQuery {

    @Schema(description = "PENDING_REVIEW/ACTIVE/REJECTED/INACTIVE/BLACKLIST")
    private String status;

    @Schema(description = "NEW/NORMAL")
    private String ratingTag;
}
