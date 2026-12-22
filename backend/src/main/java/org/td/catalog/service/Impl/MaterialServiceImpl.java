package org.td.catalog.service.Impl;

import cn.hutool.core.util.IdUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.td.basic.service.impl.BaseServiceImpl;
import org.td.catalog.domain.Material;
import org.td.catalog.mapper.MaterialMapper;
import org.td.catalog.service.IMaterialService;

import java.util.List;

@Service
public class MaterialServiceImpl extends BaseServiceImpl<Material> implements IMaterialService {

    @Autowired
    private MaterialMapper materialMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void add(Material material) {
        if (material.getId() == null) {
            material.setId(IdUtil.getSnowflakeNextId());
        }
        if (material.getUnit() == null || material.getUnit().isBlank()) {
            material.setUnit("个");
        }
        if (material.getStatus() == null) {
            material.setStatus("ACTIVE");
        }
        super.add(material);
    }

    @Override
    public List<Material> loadActive() {
        return materialMapper.loadActive();
    }

    @Override
    public List<Material> loadByCategoryId(Long categoryId) {
        return materialMapper.loadByCategoryId(categoryId);
    }
}
