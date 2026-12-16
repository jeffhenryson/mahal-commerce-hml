package com.cernecommerce.adapter.out.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * De que caixa saiu cada unidade ({@code stock_movement_box}, V238). {@code StockBoxRepositoryImpl} grava e lê por
 * SQL; a entity existe para o H2 do perfil {@code dev} criar a tabela.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@Table(name = "stock_movement_box", indexes = @Index(name = "ix_stock_movement_box_movement",
        columnList = "movement_id"))
public class StockMovementBoxEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @EqualsAndHashCode.Include
    private Long id;

    @Column(name = "movement_id", nullable = false)
    private Long movementId;

    /** Nulo = avulsa. */
    @Column(name = "box_id")
    private Long boxId;

    @Column(nullable = false, precision = 14, scale = 3)
    private BigDecimal units;
}
