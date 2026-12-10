package com.cernecommerce.core.domain.model.estoque.contagem;

/** Destaques da revisão (§2.5). */
public enum FlagRevisao {
    /** Menos caixas lacradas que o esperado: o sinal mais forte de sumiço. */
    CAIXA_FECHADA_FALTANDO,
    /** Item de caixas com menos soltas que o esperado. */
    SOLTAS_ABAIXO,
    /** Contou mais do que o sistema tinha. */
    SOBRA
}
