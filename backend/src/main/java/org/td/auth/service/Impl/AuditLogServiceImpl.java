package org.td.auth.service.Impl;

import cn.hutool.core.util.IdUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.td.auth.context.LoginUserContext;
import org.td.auth.domain.AuditLog;
import org.td.auth.mapper.AuditLogMapper;
import org.td.auth.query.AuditLogQuery;
import org.td.auth.service.IAuditLogService;
import org.td.basic.util.PageData;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 审计日志：只追加、不改不删。写入失败只告警，不能影响业务主流程。
 */
@Service
public class AuditLogServiceImpl implements IAuditLogService {

    private static final Logger log = LoggerFactory.getLogger(AuditLogServiceImpl.class);

    @Autowired
    private AuditLogMapper auditLogMapper;

    @Autowired
    private ObjectMapper objectMapper;

    @Override
    public void record(String action, String resourceType, Object resourceId, Object detail) {
        LoginUserContext.LoginUser current = LoginUserContext.get();
        record(current == null ? null : current.getUserId(),
                current == null ? null : current.getUsername(),
                action, resourceType, resourceId, detail, null);
    }

    @Override
    public void record(Long userId, String username, String action, String resourceType,
                       Object resourceId, Object detail, String ip) {
        try {
            AuditLog auditLog = new AuditLog();
            auditLog.setId(IdUtil.getSnowflakeNextId());
            auditLog.setUserId(userId);
            auditLog.setUsername(username);
            auditLog.setAction(action);
            auditLog.setResourceType(resourceType);
            auditLog.setResourceId(resourceId == null ? null : String.valueOf(resourceId));
            auditLog.setDetail(toJson(detail));
            auditLog.setIp(ip);
            auditLog.setCreatedAt(LocalDateTime.now());
            auditLogMapper.save(auditLog);
        } catch (Exception e) {
            log.warn("写审计日志失败，已忽略：action={}, resourceType={}", action, resourceType, e);
        }
    }

    @Override
    public PageData<AuditLog> queryPage(AuditLogQuery query) {
        Integer total = auditLogMapper.queryCount(query);
        if (total == null || total == 0) {
            return new PageData<>();
        }
        List<AuditLog> rows = auditLogMapper.queryData(query);
        return new PageData<>(total, rows);
    }

    private String toJson(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof String text) {
            return text;
        }
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            return String.valueOf(value);
        }
    }
}
