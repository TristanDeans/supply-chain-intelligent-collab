package org.td.basic.domain;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 所有业务实体的基类：只有一个雪花主键。
 * 主键由 Service 层 IdUtil.getSnowflakeNextId() 手工赋值，SQL 里显式写 id，不用 AUTO_INCREMENT。
 */
@Data
public class BaseDomain {

    @Schema(description = "主键（雪花 ID，序列化为字符串返回）", example = "1")
    private Long id;
}
