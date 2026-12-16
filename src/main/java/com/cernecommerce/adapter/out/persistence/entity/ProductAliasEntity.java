package com.cernecommerce.adapter.out.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Apelido do produto (V234). {@code product_id} é coluna solta, sem {@code @ManyToOne}: quem lê é a busca, em SQL,
 * e a exclusão em cascata é do banco ({@code ON DELETE CASCADE} na V234 e no {@code dev-schema.sql}).
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@Table(name = "product_alias",
        uniqueConstraints = @UniqueConstraint(name = "uk_product_alias", columnNames = {"product_id", "alias_norm"}),
        indexes = @Index(name = "idx_product_alias_product_id", columnList = "product_id"))
public class ProductAliasEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @EqualsAndHashCode.Include
    private Long id;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    @Column(name = "alias", nullable = false, length = 60)
    private String alias;

    @Column(name = "alias_norm", nullable = false, length = 60)
    private String aliasNorm;

    public ProductAliasEntity(Long productId, String alias, String aliasNorm) {
        this.productId = productId;
        this.alias = alias;
        this.aliasNorm = aliasNorm;
    }
}
