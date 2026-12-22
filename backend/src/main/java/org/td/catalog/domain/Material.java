package org.td.catalog.domain;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.td.basic.domain.BaseDomain;

import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "物料主档")
public class Material extends BaseDomain {

    @Schema(description = "物料编码，如 M-1042")
    private String code;

    private String name;

    @Schema(description = "规格，如 M10×50")
    private String spec;

    private Long categoryId;

    private String unit;

    private String status;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
