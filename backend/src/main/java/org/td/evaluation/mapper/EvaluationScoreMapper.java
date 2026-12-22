package org.td.evaluation.mapper;

import org.apache.ibatis.annotations.Param;
import org.td.basic.mapper.BaseMapper;
import org.td.evaluation.domain.EvaluationScore;

import java.util.List;

public interface EvaluationScoreMapper extends BaseMapper<EvaluationScore> {

    List<EvaluationScore> listByRunId(@Param("runId") Long runId);

    void deleteByRunId(@Param("runId") Long runId);
}
