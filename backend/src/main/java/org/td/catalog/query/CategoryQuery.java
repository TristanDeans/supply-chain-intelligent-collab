package org.td.catalog.query;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.td.basic.query.BaseQuery;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "品类查询条件")
public class CategoryQuery extends BaseQuery {

    @Schema(description = "父级 ID，0 表示大类")
    private Long parentId;

    @Schema(description = "层级：1 大类 2 小类")
    private Integer level;

    private String status;
}
