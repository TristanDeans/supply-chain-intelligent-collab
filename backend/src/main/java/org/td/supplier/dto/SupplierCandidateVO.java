package org.td.supplier.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.td.supplier.domain.SupplierQualification;

import java.math.BigDecimal;
import java.util.List;

/**
 * 给 AI 服务用的候选供应商：只含检索/评估需要的字段，不暴露银行卡等敏感信息。
 */
@Data
@Schema(description = "内部候选供应商")
public class SupplierCandidateVO {

    private Long id;

    private String code;

    private String name;

    private String status;

    private BigDecimal ratingTotal;

    private String ratingTag;

    private String province;

    private String city;

    @Schema(description = "省市合并，便于检索块 meta 使用")
    private String region;

    private List<SupplierProductVO> products;

    private List<SupplierQualification> qualifications;
}
