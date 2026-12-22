package org.td.inventory.domain;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.td.basic.domain.BaseDomain;

import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "仓库档案")
public class Warehouse extends BaseDomain {

    private String code;

    private String name;

    private String address;

    private String contactName;

    private String contactPhone;

    private String status;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
