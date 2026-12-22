package org.td.evaluation.mapper;

import org.apache.ibatis.annotations.Param;
import org.td.basic.mapper.BaseMapper;
import org.td.evaluation.domain.EvaluationResult;

public interface EvaluationResultMapper extends BaseMapper<EvaluationResult> {

    EvaluationResult loadByRunId(@Param("runId") Long runId);

    void deleteByRunId(@Param("runId") Long runId);
}
