package org.td.basic.query;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 分页查询基类：分页参数 + 关键字，各模块的 Query 继承它补充自己的过滤字段。
 */
@Data
@Schema(description = "基础分页查询条件")
public class BaseQuery {

    @Schema(description = "关键字，按当前模块支持的编码或名称模糊查询", example = "admin")
    private String keyword;

    @Schema(description = "当前页码，从1开始", example = "1")
    private Integer currentPage = 1;

    @Schema(description = "每页条数", example = "10")
    private Integer pageSize = 10;

    /** 返回给 XML 的 limit 偏移量 */
    public Integer getStart() {
        return (this.currentPage - 1) * pageSize;
    }
}
