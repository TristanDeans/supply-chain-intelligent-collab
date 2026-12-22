package org.td.catalog.mapper;

import org.apache.ibatis.annotations.Param;
import org.td.basic.mapper.BaseMapper;
import org.td.catalog.domain.Category;

import java.util.List;

public interface CategoryMapper extends BaseMapper<Category> {

    List<Category> loadByParentId(@Param("parentId") Long parentId);

    List<Category> loadActive();
}
