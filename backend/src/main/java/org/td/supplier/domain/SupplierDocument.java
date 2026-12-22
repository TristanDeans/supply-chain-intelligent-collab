package org.td.supplier.domain;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.td.basic.domain.BaseDomain;

import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "供应商文档（MinIO 对象）")
public class SupplierDocument extends BaseDomain {

    private Long supplierId;

    private Long qualificationId;

    @Schema(description = "BUSINESS_LICENSE/QUALIFICATION/PRODUCT/OTHER")
    private String docType;

    private String objectKey;

    private String originalFilename;

    private String mimeType;

    private Long fileSize;

    @Schema(description = "解析文本（供向量化）")
    private String parsedText;

    @Schema(description = "0 未同步 1 已同步 2 失败")
    private Integer vectorSync;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    private Integer deleted;
}
