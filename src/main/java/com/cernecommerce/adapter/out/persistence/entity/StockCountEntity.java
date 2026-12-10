package com.cernecommerce.adapter.out.persistence.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Entity
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@Table(name = "stock_count")
public class StockCountEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @EqualsAndHashCode.Include
    private Long id;

    @Column(name = "warehouse_id", nullable = false)
    private Long warehouseId;

    @Column(nullable = false, length = 20)
    private String status;

    @Column(nullable = false, length = 80)
    private String username;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "closed_at")
    private Instant closedAt;

    // ── V225 contagem cega: só leitura aqui (o save do balanço antigo não as toca); escritas por
    // ContagemCegaRepositoryImpl. Mapeadas para o schema do H2 em dev.
    @Column(name = "blind", nullable = false, insertable = false, updatable = false)
    @org.hibernate.annotations.ColumnDefault("false")
    private boolean blind;

    @Column(name = "scope", columnDefinition = "TEXT", insertable = false, updatable = false)
    private String scope;

    @Column(name = "snapshot_at", insertable = false, updatable = false)
    private Instant snapshotAt;

    @Column(name = "split", nullable = false, insertable = false, updatable = false)
    @org.hibernate.annotations.ColumnDefault("false")
    private boolean split;

    @Column(name = "assignments", columnDefinition = "TEXT", insertable = false, updatable = false)
    private String assignments;

    @Column(name = "paused_at", insertable = false, updatable = false)
    private Instant pausedAt;

    @Column(name = "submitted_at", insertable = false, updatable = false)
    private Instant submittedAt;

    @Column(name = "approved_by", length = 80, insertable = false, updatable = false)
    private String approvedBy;

    @Column(name = "approved_at", insertable = false, updatable = false)
    private Instant approvedAt;

    @Column(name = "display_number", unique = true, insertable = false, updatable = false)
    private Integer displayNumber;

    @OneToMany(mappedBy = "stockCount", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @ToString.Exclude
    private List<StockCountItemEntity> items = new ArrayList<>();
}
