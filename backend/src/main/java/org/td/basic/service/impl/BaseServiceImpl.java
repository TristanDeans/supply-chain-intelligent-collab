package org.td.basic.service.impl;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.td.basic.mapper.BaseMapper;
import org.td.basic.query.BaseQuery;
import org.td.basic.service.IBaseService;
import org.td.basic.util.PageData;

import java.io.Serializable;
import java.util.List;

/**
 * 基础服务实现：只做通用 CRUD，业务逻辑放各模块自己的 ServiceImpl。
 * 本项目单企业、无租户/数据权限，所以去掉了骨架里的 applyDataScope。
 */
@Transactional(readOnly = true, propagation = Propagation.SUPPORTS)
public class BaseServiceImpl<T> implements IBaseService<T> {

    @Autowired
    private BaseMapper<T> baseMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void add(T t) {
        baseMapper.save(t);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Serializable id) {
        baseMapper.remove(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(T t) {
        baseMapper.update(t);
    }

    @Override
    public T getById(Serializable id) {
        return baseMapper.loadById(id);
    }

    @Override
    public List<T> getAll() {
        return baseMapper.loadAll();
    }

    @Override
    public PageData<T> queryPage(BaseQuery query) {
        Integer total = baseMapper.queryCount(query);
        if (total == null || total == 0) {
            return new PageData<>();
        }
        return new PageData<>(total, baseMapper.queryData(query));
    }
}
