package org.td.auth.service;

import org.td.auth.domain.AuditLog;
import org.td.auth.query.AuditLogQuery;
import org.td.basic.util.PageData;

public interface IAuditLogService {

    /**
     * 记录一条审计；detail 可为任意对象，序列化为 JSON。
     */
    void record(String action, String resourceType, Object resourceId, Object detail);

    /**
     * 指定操作人记录（AI 内部回调场景）。
     */
    void record(Long userId, String username, String action, String resourceType,
                Object resourceId, Object detail, String ip);

    PageData<AuditLog> queryPage(AuditLogQuery query);
}
