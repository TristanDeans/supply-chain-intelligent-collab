package org.td.supplier.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;

@Data
@Schema(description = "供应商可供品类（带品类编码/名称）")
public class SupplierProductVO {

    private Long id;

    private Long supplierId;

    private Long categoryId;

    private String categoryCode;

    private String categoryName;

    private String materialName;

    private String spec;

    private String craft;

    private String capacity;

    private BigDecimal moq;

    private String unit;

    private BigDecimal refPrice;

    private Integer leadTimeDays;
}
