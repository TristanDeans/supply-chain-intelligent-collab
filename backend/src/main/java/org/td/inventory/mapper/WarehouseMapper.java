package org.td.inventory.mapper;

import org.td.basic.mapper.BaseMapper;
import org.td.inventory.domain.Warehouse;

import java.util.List;

public interface WarehouseMapper extends BaseMapper<Warehouse> {

    List<Warehouse> loadActive();
}
