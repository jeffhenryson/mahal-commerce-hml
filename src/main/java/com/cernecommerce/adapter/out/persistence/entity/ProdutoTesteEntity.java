package com.cernecommerce.adapter.out.persistence.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** Teste de produto (V222). {@code metricasSnapshot} é o JSON de {@code TesteMetricas}. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "produto_teste")
public class ProdutoTesteEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    @Column(nullable = false, length = 50)
    private String sku;

    @Column(name = "inicio_em", nullable = false)
    private Instant inicioEm;

    @Column(name = "prazo_dias", nullable = false)
    private int prazoDias;

    @Column(name = "estendido_dias", nullable = false)
    private int estendidoDias;

    @Column(name = "fim_previsto_em", nullable = false)
    private LocalDate fimPrevistoEm;

    @Column(name = "lote_fechado_em")
    private Instant loteFechadoEm;

    @Column(name = "congelado_em")
    private Instant congeladoEm;

    @Column(name = "quantidade_lote", precision = 14, scale = 3)
    private BigDecimal quantidadeLote;

    @Column(nullable = false, length = 15)
    private String status;

    @Column(name = "veredito_sugerido", length = 10)
    private String vereditoSugerido;

    @Column(length = 10)
    private String veredito;

    @Column(name = "acao_reprovado", length = 20)
    private String acaoReprovado;

    @Column(name = "decidido_por", length = 100)
    private String decididoPor;

    @Column(name = "decidido_em")
    private Instant decididoEm;

    @Column(columnDefinition = "TEXT")
    private String observacao;

    @Column(name = "metricas_snapshot", columnDefinition = "TEXT")
    private String metricasSnapshot;

    @Column(name = "desativar_ao_zerar_pendente", nullable = false)
    private boolean desativarAoZerarPendente;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
}
