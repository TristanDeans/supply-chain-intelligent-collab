package org.td.catalog.service.Impl;

import cn.hutool.core.util.IdUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.td.basic.service.impl.BaseServiceImpl;
import org.td.catalog.domain.Category;
import org.td.catalog.mapper.CategoryMapper;
import org.td.catalog.service.ICategoryService;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class CategoryServiceImpl extends BaseServiceImpl<Category> implements ICategoryService {

    @Autowired
    private CategoryMapper categoryMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void add(Category category) {
        if (category.getId() == null) {
            category.setId(IdUtil.getSnowflakeNextId());
        }
        if (category.getParentId() == null) {
            category.setParentId(0L);
        }
        if (category.getLevel() == null) {
            category.setLevel(category.getParentId() == 0L ? 1 : 2);
        }
        if (category.getSort() == null) {
            category.setSort(0);
        }
        if (category.getStatus() == null) {
            category.setStatus("ACTIVE");
        }
        super.add(category);
    }

    @Override
    public List<Category> tree() {
        List<Category> all = categoryMapper.loadAll();
        Map<Long, Category> index = new LinkedHashMap<>();
        for (Category category : all) {
            category.setChildren(new ArrayList<>());
            index.put(category.getId(), category);
        }
        List<Category> roots = new ArrayList<>();
        for (Category category : all) {
            Long parentId = category.getParentId();
            if (parentId == null || parentId == 0L || !index.containsKey(parentId)) {
                roots.add(category);
            } else {
                index.get(parentId).getChildren().add(category);
            }
        }
        return roots;
    }

    @Override
    public List<Category> loadActive() {
        return categoryMapper.loadActive();
    }
}
