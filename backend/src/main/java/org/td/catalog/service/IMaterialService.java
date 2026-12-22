package org.td.catalog.service;

import org.td.basic.service.IBaseService;
import org.td.catalog.domain.Material;

import java.util.List;

public interface IMaterialService extends IBaseService<Material> {

    List<Material> loadActive();

    List<Material> loadByCategoryId(Long categoryId);
}
