package org.td.inquiry.mapper;

import org.apache.ibatis.annotations.Param;
import org.td.basic.mapper.BaseMapper;
import org.td.inquiry.domain.QuoteItem;

import java.util.List;

public interface QuoteItemMapper extends BaseMapper<QuoteItem> {

    List<QuoteItem> listByQuoteId(@Param("quoteId") Long quoteId);

    List<QuoteItem> listByQuoteIds(@Param("ids") List<Long> ids);
}
