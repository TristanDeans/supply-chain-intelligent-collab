package org.td.supplier.service;

import org.td.supplier.domain.SupplierRating;

import java.util.List;

public interface ISupplierRatingService {

    /**
     * 重算供应商评级并写一条快照，同时回填 supplier.rating_total / rating_tag。
     */
    SupplierRating recalculate(Long supplierId);

    SupplierRating latest(Long supplierId);

    List<SupplierRating> history(Long supplierId);
}
