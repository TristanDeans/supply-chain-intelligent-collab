package org.td.inventory.service.Impl;

import cn.hutool.core.util.IdUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.td.auth.context.LoginUserContext;
import org.td.auth.service.IAuditLogService;
import org.td.inventory.domain.Stock;
import org.td.inventory.domain.StockMovement;
import org.td.inventory.mapper.StockMapper;
import org.td.inventory.mapper.StockMovementMapper;
import org.td.inventory.service.IStockService;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class StockServiceImpl implements IStockService {

    private static final String BUCKET_ON_HAND = "ON_HAND";
    private static final String BUCKET_IN_TRANSIT = "IN_TRANSIT";
    private static final String BUCKET_PENDING = "PENDING";
    private static final List<String> BUCKETS = List.of(BUCKET_ON_HAND, BUCKET_IN_TRANSIT, BUCKET_PENDING);

    @Autowired
    private StockMapper stockMapper;

    @Autowired
    private StockMovementMapper movementMapper;

    @Autowired
    private IAuditLogService auditLogService;

    @Override
    public void changeInTransit(Long materialId, Long warehouseId, BigDecimal delta,
                                String sourceType, Long sourceId, String remark) {
        change(materialId, warehouseId, BUCKET_IN_TRANSIT, delta, sourceType, sourceId, remark);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void change(Long materialId, Long warehouseId, String bucket, BigDecimal delta,
                       String sourceType, Long sourceId, String remark) {
        if (materialId == null || warehouseId == null || delta == null || delta.signum() == 0) {
            return;
        }
        if (!BUCKETS.contains(bucket)) {
            throw new IllegalArgumentException("未知库存口径：" + bucket);
        }
        Stock stock = stockMapper.loadByMaterialAndWarehouse(materialId, warehouseId);
        if (stock == null) {
            stock = new Stock();
            stock.setId(IdUtil.getSnowflakeNextId());
            stock.setMaterialId(materialId);
            stock.setWarehouseId(warehouseId);
            stock.setOnHand(BigDecimal.ZERO);
            stock.setInTransit(BigDecimal.ZERO);
            stock.setPending(BigDecimal.ZERO);
            stockMapper.save(stock);
        }
        BigDecimal before = readBucket(stock, bucket);
        BigDecimal after = before.add(delta);
        if (after.signum() < 0) {
            after = BigDecimal.ZERO;
        }
        writeBucket(stock, bucket, after);
        stock.setUpdatedAt(LocalDateTime.now());
        stockMapper.update(stock);

        StockMovement movement = new StockMovement();
        movement.setId(IdUtil.getSnowflakeNextId());
        movement.setMaterialId(materialId);
        movement.setWarehouseId(warehouseId);
        movement.setStockBucket(bucket);
        movement.setBizType(delta.signum() > 0 ? "IN" : "OUT");
        movement.setSourceType(sourceType);
        movement.setSourceId(sourceId);
        movement.setQtyChange(delta);
        movement.setBalanceAfter(after);
        movement.setOperatorId(LoginUserContext.currentUserId());
        movement.setRemark(remark);
        movementMapper.save(movement);
    }

    @Override
    public List<Stock> listStock(String keyword, Long warehouseId) {
        return stockMapper.listStock(keyword, warehouseId);
    }

    @Override
    public List<StockMovement> listMovements(Long materialId, Long warehouseId, int limit) {
        return movementMapper.listMovements(materialId, warehouseId, limit <= 0 ? 100 : limit);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void adjust(Long materialId, Long warehouseId, String bucket, BigDecimal delta, String reason) {
        if (delta == null || delta.signum() == 0) {
            throw new IllegalArgumentException("调整数量不能为 0");
        }
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("手工调整必须填写原因");
        }
        BigDecimal before = BigDecimal.ZERO;
        Stock stock = stockMapper.loadByMaterialAndWarehouse(materialId, warehouseId);
        if (stock != null) {
            before = readBucket(stock, bucket);
        }
        change(materialId, warehouseId, bucket, delta, "ADJUST", null, reason);

        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("bucket", bucket);
        detail.put("delta", delta);
        detail.put("before", before);
        detail.put("reason", reason);
        auditLogService.record("STOCK_ADJUST", "stock", materialId, detail);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public List<Map<String, Object>> rebuild(Long materialId, Long warehouseId) {
        List<Stock> stocks = stockMapper.listStock(null, warehouseId);
        List<Map<String, Object>> diffs = new ArrayList<>();
        for (Stock stock : stocks) {
            if (materialId != null && !materialId.equals(stock.getMaterialId())) {
                continue;
            }
            boolean changed = false;
            Map<String, Object> diff = new LinkedHashMap<>();
            diff.put("materialId", stock.getMaterialId());
            diff.put("materialName", stock.getMaterialName());
            diff.put("warehouseId", stock.getWarehouseId());
            for (String bucket : BUCKETS) {
                BigDecimal sum = movementMapper.sumByBucket(stock.getMaterialId(), stock.getWarehouseId(), bucket);
                if (sum == null) {
                    sum = BigDecimal.ZERO;
                }
                BigDecimal current = readBucket(stock, bucket);
                if (sum.compareTo(current) != 0) {
                    diff.put(bucket.toLowerCase(), current + " -> " + sum);
                    writeBucket(stock, bucket, sum);
                    changed = true;
                }
            }
            if (changed) {
                stock.setUpdatedAt(LocalDateTime.now());
                stockMapper.update(stock);
                diffs.add(diff);
                auditLogService.record("STOCK_REBUILD", "stock", stock.getMaterialId(), diff);
            }
        }
        return diffs;
    }

    private BigDecimal readBucket(Stock stock, String bucket) {
        BigDecimal value = switch (bucket) {
            case BUCKET_ON_HAND -> stock.getOnHand();
            case BUCKET_IN_TRANSIT -> stock.getInTransit();
            default -> stock.getPending();
        };
        return value == null ? BigDecimal.ZERO : value;
    }

    private void writeBucket(Stock stock, String bucket, BigDecimal value) {
        switch (bucket) {
            case BUCKET_ON_HAND -> stock.setOnHand(value);
            case BUCKET_IN_TRANSIT -> stock.setInTransit(value);
            default -> stock.setPending(value);
        }
    }
}
