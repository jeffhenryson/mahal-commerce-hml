package com.cernecommerce.adapter.out.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** Registro de uma mescla de clientes (V241). É histórico: {@code origemId} continua o do cadastro absorvido. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@Table(name = "customer_merge")
public class MesclaClientesEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @EqualsAndHashCode.Include
    private Long id;

    @Column(name = "origem_id", nullable = false)
    private Long origemId;

    @Column(name = "destino_id", nullable = false)
    private Long destinoId;

    @Column(nullable = false, length = 300)
    private String motivo;

    /** JSON: tabela → ids. */
    @Column(nullable = false, columnDefinition = "TEXT")
    private String movidos;

    @Column(name = "merged_by", nullable = false, length = 120)
    private String mergedBy;

    @Column(name = "merged_at", nullable = false)
    private Instant mergedAt;
}
