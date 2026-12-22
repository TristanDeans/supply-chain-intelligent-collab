package org.td.supplier.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.td.supplier.domain.Supplier;
import org.td.supplier.domain.SupplierApplication;
import org.td.supplier.domain.SupplierProduct;
import org.td.supplier.domain.SupplierQualification;
import org.td.supplier.domain.SupplierRating;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 供应商详情聚合：主档 + 产品目录 + 资质 + 文件（带 15 分钟预签名地址）+ 最新评级。
 * 审核页查看申请时也会填充 application。
 */
@Data
@Schema(description = "供应商详情")
public class SupplierDetailVO {

    private Supplier supplier;

    private SupplierApplication application;

    private List<SupplierProduct> products;

    private List<SupplierQualification> qualifications;

    private List<DocumentVO> documents;

    private SupplierRating latestRating;

    @Data
    @Schema(description = "供应商文件")
    public static class DocumentVO {

        private Long id;

        private Long qualificationId;

        private String docType;

        private String originalFilename;

        private String mimeType;

        private Long fileSize;

        @Schema(description = "MinIO 预签名下载地址")
        private String url;

        private LocalDateTime createdAt;
    }
}
