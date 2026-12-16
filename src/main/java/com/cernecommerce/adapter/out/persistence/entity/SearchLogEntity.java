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

import java.time.Instant;

/** Busca registrada (V236). Só termo, tela, tipo, resultados, SKU clicado, usuário e data: nenhum dado de cliente. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@Table(name = "search_log", indexes = {
        @Index(name = "idx_search_log_termo_norm", columnList = "termo_norm, created_at"),
        @Index(name = "idx_search_log_created_at", columnList = "created_at")})
public class SearchLogEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @EqualsAndHashCode.Include
    private Long id;

    @Column(name = "termo", nullable = false, length = 100)
    private String termo;

    @Column(name = "termo_norm", nullable = false, length = 100)
    private String termoNorm;

    @Column(name = "tela", nullable = false, length = 40)
    private String tela;

    @Column(name = "tipo", nullable = false, length = 30)
    private String tipo;

    @Column(name = "resultados", nullable = false)
    private int resultados;

    @Column(name = "sku_clicado", length = 50)
    private String skuClicado;

    @Column(name = "usuario_id")
    private Long usuarioId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
}
