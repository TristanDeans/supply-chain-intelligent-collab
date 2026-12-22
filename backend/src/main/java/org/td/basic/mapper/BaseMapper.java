package org.td.basic.mapper;

import org.td.basic.query.BaseQuery;

import java.io.Serializable;
import java.util.List;

/**
 * Mapper 基接口：所有模块 Mapper 继承它，对应 XML 里的固定 SQL 片段。
 * 与骨架一致：save / remove / update / loadById / loadAll / queryData / queryCount。
 */
public interface BaseMapper<T> {

    void save(T t);

    void remove(Serializable id);

    void update(T t);

    T loadById(Serializable id);

    List<T> loadAll();

    List<T> queryData(BaseQuery query);

    Integer queryCount(BaseQuery query);
}
