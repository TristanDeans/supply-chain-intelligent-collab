package org.td.inquiry.mapper;

import org.apache.ibatis.annotations.Param;
import org.td.basic.mapper.BaseMapper;
import org.td.inquiry.domain.NotificationLog;

import java.util.List;

public interface NotificationLogMapper extends BaseMapper<NotificationLog> {

    List<NotificationLog> listByBiz(@Param("bizType") String bizType, @Param("bizId") Long bizId);
}
