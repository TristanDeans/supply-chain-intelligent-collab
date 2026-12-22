package org.td.agent.mapper;

import org.apache.ibatis.annotations.Param;
import org.td.agent.domain.AgentMessage;
import org.td.basic.mapper.BaseMapper;

import java.util.List;

public interface AgentMessageMapper extends BaseMapper<AgentMessage> {

    List<AgentMessage> listByRunId(@Param("runId") Long runId);
}