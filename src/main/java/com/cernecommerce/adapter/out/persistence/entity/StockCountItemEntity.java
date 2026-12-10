package com.cernecommerce.adapter.out.persistence.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Entity
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
// Sem @UniqueConstraint aqui de propósito (mesmo caso de CashbackRateEntity/uk_cashback_rate_
// active_scope): a unicidade real é condicional — (stock_count_id, sku) só quando lot_code é
// nulo, (stock_count_id, sku, lot_code) quando não é — e @UniqueConstraint não expressa WHERE.
// Os dois índices únicos parciais vivem só na migration (V75); aqui a garantia é de aplicação,
// em EstoqueService.recordCountedItem/StockCount.withCountedItem.
@Table(name = "stock_count_item")
public class StockCountItemEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @EqualsAndHashCode.Include
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "stock_count_id", nullable = false)
    @ToString.Exclude
    private StockCountEntity stockCount;

    @Column(nullable = false, length = 50)
    private String sku;

    // V227 — nula no item da contagem cega ainda não contado.
    @Column(name = "counted_quantity", precision = 14, scale = 3)
    private BigDecimal countedQuantity;

    /** Nulo enquanto a contagem está aberta; preenchido no fechamento. */
    @Column(name = "expected_quantity", precision = 14, scale = 3)
    private BigDecimal expectedQuantity;

    @Column(precision = 14, scale = 3)
    private BigDecimal difference;

    @Column(name = "lot_code", length = 50)
    private String lotCode;

    // ── V227 contagem cega: só leitura aqui; escritas por ContagemCegaRepositoryImpl.
    @Column(name = "kind", nullable = false, length = 10, insertable = false, updatable = false)
    @org.hibernate.annotations.ColumnDefault("'UNIDADES'")
    private String kind;

    @Column(name = "category_id", insertable = false, updatable = false)
    private Long categoryId;

    @Column(name = "sort_key", length = 400, insertable = false, updatable = false)
    private String sortKey;

    @Column(name = "counted_closed_boxes", insertable = false, updatable = false)
    private Integer countedClosedBoxes;

    @Column(name = "counted_loose", precision = 14, scale = 3, insertable = false, updatable = false)
    private BigDecimal countedLoose;

    @Column(name = "counted_packaging", columnDefinition = "TEXT", insertable = false, updatable = false)
    private String countedPackaging;

    @Column(name = "counted_at", insertable = false, updatable = false)
    private Instant countedAt;

    @Column(name = "counted_by", length = 80, insertable = false, updatable = false)
    private String countedBy;

    @Column(name = "recounted", nullable = false, insertable = false, updatable = false)
    @org.hibernate.annotations.ColumnDefault("false")
    private boolean recounted;

    @Column(name = "first_attempt", precision = 14, scale = 3, insertable = false, updatable = false)
    private BigDecimal firstAttempt;

    @Column(name = "scanned_box_codes", columnDefinition = "TEXT", insertable = false, updatable = false)
    private String scannedBoxCodes;

    @Column(name = "expected_at_count", precision = 14, scale = 3, insertable = false, updatable = false)
    private BigDecimal expectedAtCount;

    @Column(name = "expected_closed_at_count", insertable = false, updatable = false)
    private Integer expectedClosedAtCount;

    @Column(name = "expected_loose_at_count", precision = 14, scale = 3, insertable = false, updatable = false)
    private BigDecimal expectedLooseAtCount;

    @Column(name = "skipped", nullable = false, insertable = false, updatable = false)
    @org.hibernate.annotations.ColumnDefault("false")
    private boolean skipped;

    @Column(name = "not_found", nullable = false, insertable = false, updatable = false)
    @org.hibernate.annotations.ColumnDefault("false")
    private boolean notFound;

    @Column(name = "assigned_to", length = 80, insertable = false, updatable = false)
    private String assignedTo;

    @Column(name = "reason", length = 30, insertable = false, updatable = false)
    private String reason;

    @Column(name = "reason_text", length = 500, insertable = false, updatable = false)
    private String reasonText;

    @Column(name = "decision", length = 12, insertable = false, updatable = false)
    private String decision;

    @Column(name = "decided_by", length = 80, insertable = false, updatable = false)
    private String decidedBy;

    @Column(name = "decided_at", insertable = false, updatable = false)
    private Instant decidedAt;

    @Column(name = "recount_requested_for", length = 80, insertable = false, updatable = false)
    private String recountRequestedFor;

    /** V228 — cigarro por modelo: SKU e fator de cada nível (JSON). Escrito por {@code ContagemCegaRepositoryImpl}. */
    @Column(name = "packaging_levels", columnDefinition = "TEXT", insertable = false, updatable = false)
    private String packagingLevels;

    /** V228 — esperado por nível no momento da contagem (JSON). */
    @Column(name = "expected_packaging", columnDefinition = "TEXT", insertable = false, updatable = false)
    private String expectedPackaging;

}
