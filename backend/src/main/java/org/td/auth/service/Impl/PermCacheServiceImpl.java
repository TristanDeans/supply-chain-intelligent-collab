package org.td.auth.service.Impl;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.td.auth.constant.AuthConstants;
import org.td.auth.mapper.SysPermissionMapper;
import org.td.auth.service.IPermCacheService;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * 权限码缓存：Redis Set（auth:perm:{userId}），TTL 与 token 同寿（30 分钟）。
 * Redis 故障时回源数据库，取不到时由调用方按 fail-closed 处理。
 */
@Service
public class PermCacheServiceImpl implements IPermCacheService {

    private static final Logger log = LoggerFactory.getLogger(PermCacheServiceImpl.class);

    private static final long TTL_MINUTES = 30L;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @Autowired
    private SysPermissionMapper permissionMapper;

    @Override
    public Set<String> permCodesOf(Long userId) {
        String key = AuthConstants.REDIS_PERM_PREFIX + userId;

        try {
            Set<String> cached = stringRedisTemplate.opsForSet().members(key);
            if (cached != null && !cached.isEmpty()) {
                return cached;
            }
        } catch (Exception e) {
            log.warn("权限缓存读取失败，回源数据库：userId={}", userId, e);
        }

        List<String> codes = permissionMapper.loadPermCodesByUserId(userId);
        Set<String> result = codes == null ? new LinkedHashSet<>() : new LinkedHashSet<>(codes);

        if (!result.isEmpty()) {
            try {
                stringRedisTemplate.opsForSet().add(key, result.toArray(new String[0]));
                stringRedisTemplate.expire(key, TTL_MINUTES, TimeUnit.MINUTES);
            } catch (Exception e) {
                log.warn("权限缓存写入失败，已忽略：userId={}", userId, e);
            }
        }
        return result;
    }

    @Override
    public void evict(Collection<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return;
        }
        try {
            List<String> keys = new ArrayList<>();
            for (Long userId : userIds) {
                if (userId != null) {
                    keys.add(AuthConstants.REDIS_PERM_PREFIX + userId);
                }
            }
            if (!keys.isEmpty()) {
                stringRedisTemplate.delete(keys);
            }
        } catch (Exception e) {
            log.warn("清理权限缓存失败，已忽略：userIds={}", userIds, e);
        }
    }

    @Override
    public void evictAll() {
        try {
            Set<String> keys = stringRedisTemplate.keys(AuthConstants.REDIS_PERM_PREFIX + "*");
            if (keys != null && !keys.isEmpty()) {
                stringRedisTemplate.delete(new ArrayList<>(keys));
            }
        } catch (Exception e) {
            log.warn("清理全部权限缓存失败，已忽略", e);
        }
    }
}
