package org.td.inquiry.mapper;

import org.apache.ibatis.annotations.Param;
import org.td.basic.mapper.BaseMapper;
import org.td.inquiry.domain.Inquiry;

import java.time.LocalDateTime;
import java.util.List;

public interface InquiryMapper extends BaseMapper<Inquiry> {

    Integer maxDailySeq(@Param("prefix") String prefix);

    void updateStatus(@Param("id") Long id, @Param("status") String status, @Param("closedAt") LocalDateTime closedAt);

    void markSent(@Param("id") Long id, @Param("sentAt") LocalDateTime sentAt);

    List<Inquiry> loadTimeoutable(@Param("now") LocalDateTime now);
}
