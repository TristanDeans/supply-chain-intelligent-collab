package org.td.inventory.service;

import org.td.basic.service.IBaseService;
import org.td.inventory.domain.Warehouse;

import java.util.List;

public interface IWarehouseService extends IBaseService<Warehouse> {

    List<Warehouse> loadActive();
}
