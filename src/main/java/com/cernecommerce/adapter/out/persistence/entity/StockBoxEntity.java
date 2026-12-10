package com.cernecommerce.adapter.out.persistence.entity;

import com.cernecommerce.core.domain.model.estoque.caixa.BoxOpenReason;
import com.cernecommerce.core.domain.model.estoque.caixa.StockBoxStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** Uma caixa ({@code stock_box}, V224). O código é gravado logo depois do INSERT, a partir do id. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@Table(name = "stock_box", indexes = {
        @Index(name = "ux_stock_box_code", columnList = "code", unique = true),
        @Index(name = "ix_stock_box_sku_wh_status", columnList = "sku, warehouse_id, status, received_at")})
public class StockBoxEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @EqualsAndHashCode.Include
    private Long id;

    @Column(nullable = false, length = 50)
    private String sku;

    @Column(name = "warehouse_id", nullable = false)
    private Long warehouseId;

    @Column(length = 20)
    private String code;

    @Column(name = "initial_units", nullable = false)
    private int initialUnits;

    @Column(name = "remaining_units", nullable = false)
    private int remainingUnits;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private StockBoxStatus status;

    @Column(name = "entry_movement_id")
    private Long entryMovementId;

    @Column(name = "goods_receipt_id")
    private Long goodsReceiptId;

    @Column(name = "stock_count_id")
    private Long stockCountId;

    @Column(name = "received_at", nullable = false)
    private Instant receivedAt;

    @Column(name = "opened_at")
    private Instant openedAt;

    @Column(name = "opened_by", length = 80)
    private String openedBy;

    @Enumerated(EnumType.STRING)
    @Column(name = "open_reason", length = 10)
    private BoxOpenReason openReason;

    @Column(name = "open_order_id")
    private Long openOrderId;

    @Column(name = "open_movement_id")
    private Long openMovementId;

    @Column(name = "emptied_at")
    private Instant emptiedAt;

    @Column(name = "lost_at")
    private Instant lostAt;

    @Column(name = "lost_count_id")
    private Long lostCountId;

    @Column(name = "close_reason", length = 30)
    private String closeReason;

    @Version
    @Column(nullable = false)
    private long version;
}
