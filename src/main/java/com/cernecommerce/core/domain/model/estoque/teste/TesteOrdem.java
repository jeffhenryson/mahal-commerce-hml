package com.cernecommerce.core.domain.model.estoque.teste;

/** Ordem da aba Em teste ({@code GET /estoque/testes?sort=}). */
public enum TesteOrdem {
    /** Menor tempo médio para vender (sem venda vai para o fim). */
    MAIS_RAPIDO,
    /** Maior tempo médio (sem venda vai para o começo: é o mais lento de todos). */
    MAIS_LENTO,
    /** Maior % do lote vendido. */
    PERCENT_VENDIDO,
    /** Fim previsto mais próximo. */
    PRAZO
}
