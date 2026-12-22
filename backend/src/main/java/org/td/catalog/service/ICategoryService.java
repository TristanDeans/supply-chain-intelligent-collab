package org.td.catalog.service;

import org.td.basic.service.IBaseService;
import org.td.catalog.domain.Category;

import java.util.List;

public interface ICategoryService extends IBaseService<Category> {

    /**
     * 两级品类树：大类下挂小类。
     */
    List<Category> tree();

    List<Category> loadActive();
}
