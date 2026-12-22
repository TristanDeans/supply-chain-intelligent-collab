package org.td.auth.service;

import java.util.Collection;
import java.util.Set;

/**
 * 用户权限码缓存：Redis Set 优先，未命中回源数据库并回填。
 */
public interface IPermCacheService {

    Set<String> permCodesOf(Long userId);

    void evict(Collection<Long> userIds);

    void evictAll();
}
