package org.td.supplier.mapper;

import org.apache.ibatis.annotations.Param;
import org.td.basic.mapper.BaseMapper;
import org.td.supplier.domain.Supplier;

import java.math.BigDecimal;
import java.util.List;

public interface SupplierMapper extends BaseMapper<Supplier> {

    /**
     * 结构化候选：启用供应商，按品类（含父品类）与关键词分词过滤。
     * 关键词会被拆成多个词元（如 “M8 螺栓” → ["M8", "螺栓"]），
     * 要求同一产品同时命中所有词元（物料名/规格/编码），避免物料名带规格时搜不到供应商。
     */
    List<Supplier> searchCandidates(@Param("categoryCodes") List<String> categoryCodes,
                                    @Param("keywords") List<String> keywords,
                                    @Param("limit") int limit);

    Supplier loadByCreditCode(@Param("creditCode") String creditCode);

    Supplier loadByContactEmail(@Param("email") String email);

    /**
     * 当前最大序列号，用于生成 SUP-0001 形式的编码。
     */
    Integer maxCodeSeq();

    void updateRating(@Param("id") Long id, @Param("ratingTotal") BigDecimal ratingTotal,
                      @Param("ratingTag") String ratingTag);

    void updateStatus(@Param("id") Long id, @Param("status") String status);
}
