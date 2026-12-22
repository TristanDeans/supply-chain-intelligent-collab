package org.td.inquiry.mapper;

import org.apache.ibatis.annotations.Param;
import org.td.basic.mapper.BaseMapper;
import org.td.inquiry.domain.AccessToken;

import java.time.LocalDateTime;

public interface AccessTokenMapper extends BaseMapper<AccessToken> {

    AccessToken loadByHash(@Param("tokenHash") String tokenHash);

    void revokeByInquiry(@Param("inquiryId") Long inquiryId, @Param("revokedAt") LocalDateTime revokedAt);

    void revokeByPo(@Param("poId") Long poId, @Param("revokedAt") LocalDateTime revokedAt);

    AccessToken loadLatestByPoAndSupplier(@Param("poId") Long poId, @Param("supplierId") Long supplierId);

    void incrementVisit(@Param("id") Long id, @Param("now") LocalDateTime now);

    void updateLastSubmit(@Param("id") Long id, @Param("time") LocalDateTime time);
}
