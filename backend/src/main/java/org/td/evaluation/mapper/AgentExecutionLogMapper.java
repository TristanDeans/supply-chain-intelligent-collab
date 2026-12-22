package org.td.evaluation.mapper;

import org.apache.ibatis.annotations.Param;
import org.td.basic.mapper.BaseMapper;
import org.td.evaluation.domain.AgentExecutionLog;

import java.util.List;

public interface AgentExecutionLogMapper extends BaseMapper<AgentExecutionLog> {

    List<AgentExecutionLog> listByRunId(@Param("runId") Long runId);
}
