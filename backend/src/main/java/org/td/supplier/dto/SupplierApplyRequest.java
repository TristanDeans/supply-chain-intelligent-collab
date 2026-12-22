package org.td.supplier.dto;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.td.basic.jackson.FlexibleBigDecimalDeserializer;
import org.td.basic.jackson.FlexibleIntegerDeserializer;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 供应商注册申请入参：公开申请接口以 multipart 提交，payload 字段是本对象的 JSON 字符串。
 */
@Data
@Schema(description = "供应商注册申请")
public class SupplierApplyRequest {

    @Schema(description = "企业名称")
    private String name;

    @Schema(description = "统一社会信用代码")
    private String unifiedCreditCode;

    private String legalRep;

    @Schema(description = "SMALL/MEDIUM/LARGE")
    private String scale;

    private String province;

    private String city;

    private String address;

    private String contactName;

    private String contactPhone;

    @Schema(description = "接收询价/订单的邮箱")
    private String contactEmail;

    @Schema(description = "申请人姓名")
    private String applicantName;

    @Schema(description = "可供品类清单")
    private List<ProductItem> products;

    @Schema(description = "资质清单")
    private List<QualificationItem> qualifications;

    @Data
    @Schema(description = "可供品类")
    public static class ProductItem {

        private Long categoryId;

        private String materialName;

        private String spec;

        private String craft;

        private String capacity;

        @JsonDeserialize(using = FlexibleBigDecimalDeserializer.class)
        private BigDecimal moq;

        private String unit;

        @JsonDeserialize(using = FlexibleBigDecimalDeserializer.class)
        private BigDecimal refPrice;

        @JsonDeserialize(using = FlexibleIntegerDeserializer.class)
        private Integer leadTimeDays;
    }

    @Data
    @Schema(description = "资质")
    public static class QualificationItem {

        @Schema(description = "BUSINESS_LICENSE/ISO9001/...")
        private String qualType;

        private String certNo;

        private String issuer;

        private LocalDate validFrom;

        private LocalDate validUntil;

        @Schema(description = "对应上传文件在 files 数组中的下标，可为空")
        private Integer fileIndex;
    }
}
