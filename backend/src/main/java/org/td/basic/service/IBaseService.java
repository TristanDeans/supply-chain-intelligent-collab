package org.td.basic.service;

import org.td.basic.query.BaseQuery;
import org.td.basic.util.PageData;

import java.io.Serializable;
import java.util.List;

/**
 * 基础服务：增删改查 + 分页。
 */
public interface IBaseService<T> {

    void add(T t);

    void delete(Serializable id);

    void update(T t);

    T getById(Serializable id);

    List<T> getAll();

    PageData<T> queryPage(BaseQuery query);
}
