package org.td.inquiry.mapper;

import org.apache.ibatis.annotations.Param;
import org.td.basic.mapper.BaseMapper;
import org.td.inquiry.domain.Quote;

import java.util.List;

public interface QuoteMapper extends BaseMapper<Quote> {

    Integer nextVersion(@Param("inquiryId") Long inquiryId, @Param("supplierId") Long supplierId);

    void markPreviousNotLatest(@Param("inquiryId") Long inquiryId, @Param("supplierId") Long supplierId);

    Quote loadLatestByInquiryAndSupplier(@Param("inquiryId") Long inquiryId, @Param("supplierId") Long supplierId);

    List<Quote> listByInquiryId(@Param("inquiryId") Long inquiryId);
}
