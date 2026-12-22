package org.td.inventory.service;

import org.td.inventory.domain.Stock;
import org.td.inventory.domain.StockMovement;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public interface IStockService {

    /**
     * 只改在途：下单发送 +数量，超时/关闭 -数量。库存只能通过流水改变。
     *
     * @param sourceType PO_SEND / PO_EXPIRE 等
     * @param sourceId   关联单据 ID（订单 ID）
     */
    void changeInTransit(Long materialId, Long warehouseId, BigDecimal delta,
                         String sourceType, Long sourceId, String remark);

    /**
     * 通用库存变更：bucket = ON_HAND / IN_TRANSIT / PENDING。
     */
    void change(Long materialId, Long warehouseId, String bucket, BigDecimal delta,
                String sourceType, Long sourceId, String remark);

    List<Stock> listStock(String keyword, Long warehouseId);

    List<StockMovement> listMovements(Long materialId, Long warehouseId, int limit);

    /**
     * 手工调整（填原因，记审计）。
     */
    void adjust(Long materialId, Long warehouseId, String bucket, BigDecimal delta, String reason);

    /**
     * 按流水重建库存并返回核对差异。
     */
    List<Map<String, Object>> rebuild(Long materialId, Long warehouseId);
}
