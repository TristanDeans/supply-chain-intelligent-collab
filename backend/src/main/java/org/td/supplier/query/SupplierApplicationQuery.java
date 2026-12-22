package org.td.supplier.query;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.td.basic.query.BaseQuery;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "供应商申请查询条件")
public class SupplierApplicationQuery extends BaseQuery {

    @Schema(description = "PENDING/APPROVED/REJECTED")
    private String status;

    private Long supplierId;
}
