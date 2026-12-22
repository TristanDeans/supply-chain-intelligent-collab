package org.td.evaluation.mapper;

import org.apache.ibatis.annotations.Param;
import org.td.basic.mapper.BaseMapper;
import org.td.evaluation.domain.Approval;

import java.time.LocalDateTime;

public interface ApprovalMapper extends BaseMapper<Approval> {

    Approval loadByBiz(@Param("bizType") String bizType, @Param("bizId") Long bizId);

    int decide(@Param("id") Long id, @Param("status") String status,
               @Param("approverId") Long approverId, @Param("comment") String comment,
               @Param("decidedAt") LocalDateTime decidedAt);
}
