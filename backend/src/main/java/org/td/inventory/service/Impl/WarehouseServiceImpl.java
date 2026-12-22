package org.td.inventory.service.Impl;

import cn.hutool.core.util.IdUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.td.basic.service.impl.BaseServiceImpl;
import org.td.inventory.domain.Warehouse;
import org.td.inventory.mapper.WarehouseMapper;
import org.td.inventory.service.IWarehouseService;

import java.util.List;

@Service
public class WarehouseServiceImpl extends BaseServiceImpl<Warehouse> implements IWarehouseService {

    @Autowired
    private WarehouseMapper warehouseMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void add(Warehouse warehouse) {
        if (warehouse.getId() == null) {
            warehouse.setId(IdUtil.getSnowflakeNextId());
        }
        if (warehouse.getStatus() == null) {
            warehouse.setStatus("ACTIVE");
        }
        super.add(warehouse);
    }

    @Override
    public List<Warehouse> loadActive() {
        return warehouseMapper.loadActive();
    }
}
