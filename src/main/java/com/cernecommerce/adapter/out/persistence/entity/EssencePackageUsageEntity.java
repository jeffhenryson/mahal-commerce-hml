package com.cernecommerce.adapter.out.persistence.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

/** PDV-F064 — uso do pacote de essência do cliente numa sessão. Tabela {@code essence_package_usage} (V214). */
@Getter
@Setter
@NoArgsConstructor
@Entity
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@Table(name = "essence_package_usage", indexes = {
        @Index(name = "ix_essence_package_usage_item", columnList = "order_item_id, reversed_at"),
        @Index(name = "ix_essence_package_usage_customer", columnList = "customer_id"),
        @Index(name = "ix_essence_package_usage_comanda_item", columnList = "comanda_item_id")})
public class EssencePackageUsageEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @EqualsAndHashCode.Include
    private Long id;

    @Column(name = "customer_id")
    private Long customerId;

    @Column(name = "order_id", nullable = false)
    private Long orderId;

    @Column(name = "order_item_id", nullable = false)
    private Long orderItemId;

    // Sem FK: a linha removida da mesa sai de comanda_item, e o uso fica, estornado.
    @Column(name = "comanda_item_id", nullable = false)
    private Long comandaItemId;

    @Column(name = "table_label", length = 100)
    private String tableLabel;

    @Column(name = "used_at", nullable = false)
    private Instant usedAt;

    @Column(name = "operator_id")
    private Long operatorId;

    @Column(name = "reversed_at")
    private Instant reversedAt;
}
