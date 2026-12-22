package org.td.catalog.mapper;

import org.apache.ibatis.annotations.Param;
import org.td.basic.mapper.BaseMapper;
import org.td.catalog.domain.Material;

import java.util.List;

public interface MaterialMapper extends BaseMapper<Material> {

    List<Material> loadByCategoryId(@Param("categoryId") Long categoryId);

    List<Material> loadActive();

    /**
     * 按名称模糊匹配物料主档：需求明细没挂物料 ID 时，用名称回填库存归属。
     */
    Material loadByFuzzyName(@Param("name") String name);
}
