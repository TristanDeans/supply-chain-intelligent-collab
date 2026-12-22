package org.td.catalog.domain;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.td.basic.domain.BaseDomain;

import java.time.LocalDateTime;
import java.util.List;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "品类字典")
public class Category extends BaseDomain {

    private Long parentId;

    @Schema(description = "品类编码，如 FASTENER / BOLT")
    private String code;

    private String name;

    @Schema(description = "1 大类 2 小类")
    private Integer level;

    private Integer sort;

    private String status;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    @Schema(description = "树形结构中的子品类，仅查询返回时填充")
    private List<Category> children;
}
