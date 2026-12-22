package org.td.evaluation.mapper;

import org.apache.ibatis.annotations.Param;
import org.td.basic.mapper.BaseMapper;
import org.td.evaluation.domain.EvaluationRun;

import java.time.LocalDateTime;

public interface EvaluationRunMapper extends BaseMapper<EvaluationRun> {

    int updateStatus(@Param("id") Long id, @Param("status") String status,
                     @Param("errorCode") String errorCode, @Param("errorMsg") String errorMsg,
                     @Param("finishedAt") LocalDateTime finishedAt);

    void updateInquiryId(@Param("id") Long id, @Param("inquiryId") Long inquiryId);

    EvaluationRun loadByInquiryId(@Param("inquiryId") Long inquiryId);

    EvaluationRun loadLatestByDemandId(@Param("demandId") Long demandId);

    EvaluationRun loadByThreadId(@Param("threadId") String threadId);
}
