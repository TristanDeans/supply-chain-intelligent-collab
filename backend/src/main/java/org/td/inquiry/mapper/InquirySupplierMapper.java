package org.td.inquiry.mapper;

import org.apache.ibatis.annotations.Param;
import org.td.basic.mapper.BaseMapper;
import org.td.inquiry.domain.InquirySupplier;

import java.time.LocalDateTime;
import java.util.List;

public interface InquirySupplierMapper extends BaseMapper<InquirySupplier> {

    List<InquirySupplier> listByInquiryId(@Param("inquiryId") Long inquiryId);

    InquirySupplier loadByInquiryAndSupplier(@Param("inquiryId") Long inquiryId, @Param("supplierId") Long supplierId);

    void updateSendStatus(@Param("id") Long id, @Param("sendStatus") String sendStatus,
                          @Param("sentAt") LocalDateTime sentAt, @Param("lastError") String lastError,
                          @Param("retryCount") Integer retryCount);

    void markResponded(@Param("id") Long id, @Param("respondedAt") LocalDateTime respondedAt);

    List<InquirySupplier> listRetryable(@Param("limit") int limit);
}
