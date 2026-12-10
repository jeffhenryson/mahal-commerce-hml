package com.cernecommerce.adapter.out.persistence.repository;

import com.cernecommerce.adapter.out.persistence.entity.StockBoxEntity;
import com.cernecommerce.core.domain.model.estoque.caixa.StockBoxStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface StockBoxJpaRepository extends JpaRepository<StockBoxEntity, Long> {

    List<StockBoxEntity> findBySkuAndWarehouseIdAndStatusIn(String sku, Long warehouseId,
            Collection<StockBoxStatus> statuses);

    List<StockBoxEntity> findBySkuAndStatusIn(String sku, Collection<StockBoxStatus> statuses);

    List<StockBoxEntity> findBySkuAndWarehouseId(String sku, Long warehouseId);

    List<StockBoxEntity> findBySku(String sku);

    List<StockBoxEntity> findBySkuInAndWarehouseIdAndStatusIn(Collection<String> skus, Long warehouseId,
            Collection<StockBoxStatus> statuses);

    List<StockBoxEntity> findBySkuInAndStatusIn(Collection<String> skus, Collection<StockBoxStatus> statuses);

    List<StockBoxEntity> findByStatusAndWarehouseIdOrderByOpenedAtAscIdAsc(StockBoxStatus status, Long warehouseId);

    List<StockBoxEntity> findByStatusOrderByOpenedAtAscIdAsc(StockBoxStatus status);

    List<StockBoxEntity> findByOpenOrderIdOrderByIdAsc(Long openOrderId);

    List<StockBoxEntity> findByGoodsReceiptIdOrderByIdAsc(Long goodsReceiptId);
}
