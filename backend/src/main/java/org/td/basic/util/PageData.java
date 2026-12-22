package org.td.basic.util;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * 分页返回：{total, datas}。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "分页返回数据")
public class PageData<T> {

    @Schema(description = "符合条件的总记录数", example = "100")
    private Integer total = 0;

    @Schema(description = "当前页数据列表")
    private List<T> datas = new ArrayList<>();
}
