package org.td.receipt.query;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.td.basic.query.BaseQuery;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "到货单分页查询")
public class ReceiptQuery extends BaseQuery {

    private Long poId;

    private String status;
}
