package org.td.auth.mapper;

import org.apache.ibatis.annotations.Param;
import org.td.auth.domain.AuditLog;
import org.td.auth.query.AuditLogQuery;

import java.util.List;

/**
 * 审计日志只追加、不改不删，所以不继承 BaseMapper。
 */
public interface AuditLogMapper {

    void save(AuditLog log);

    List<AuditLog> queryData(AuditLogQuery query);

    Integer queryCount(AuditLogQuery query);

    /**
     * 某条业务单据的完整操作记录（订单详情时间线用）。
     */
    List<AuditLog> listByResource(@Param("resourceType") String resourceType,
                                  @Param("resourceId") String resourceId);
}
