package com.cernecommerce.adapter.out.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * Foto do estoque no início da contagem cega (V226). Escrita e lida por {@code ContagemCegaRepositoryImpl} via JDBC;
 * a entity existe para o schema do H2 em dev.
 */
@Getter
@Setter
@Entity
@Table(name = "stock_count_snapshot",
        uniqueConstraints = @UniqueConstraint(name = "uk_stock_count_snapshot_sku", columnNames = {"count_id", "sku"}))
public class StockCountSnapshotEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "count_id", nullable = false)
    private Long countId;

    @Column(nullable = false, length = 50)
    private String sku;

    @Column(nullable = false, precision = 14, scale = 3)
    private BigDecimal quantity;

    @Column(name = "closed_boxes")
    private Integer closedBoxes;

    @Column(name = "closed_units")
    private Integer closedUnits;

    @Column(name = "open_units")
    private Integer openUnits;

    @Column(name = "loose_units", precision = 14, scale = 3)
    private BigDecimal looseUnits;

    @Column(columnDefinition = "TEXT")
    private String packaging;

    @Column(name = "unit_cost", precision = 14, scale = 2)
    private BigDecimal unitCost;

    @Column(name = "sale_price", precision = 14, scale = 2)
    private BigDecimal salePrice;

    @Column(name = "category_id")
    private Long categoryId;

    @Column(name = "brand_id")
    private Long brandId;

    @Column(name = "sort_key", length = 400)
    private String sortKey;
}
