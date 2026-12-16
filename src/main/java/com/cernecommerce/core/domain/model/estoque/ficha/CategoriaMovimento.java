package com.cernecommerce.core.domain.model.estoque.ficha;

/** O que uma movimentação foi para a loja, na ficha do produto. O {@code tipo} (ENTRADA, SAIDA, AJUSTE) só diz o sinal. */
public enum CategoriaMovimento {
    /** Compra, estoque inicial ou entrada manual. */
    ENTRADA,
    /** Saída por pedido, comanda ou reserva do app. */
    VENDA,
    /** Ajuste de saldo ou saída manual (perda, acerto). */
    AJUSTE,
    /** Volta de venda: reembolso, troca, item tirado da comanda. */
    DEVOLUCAO,
    /** Embalagem quebrada para repor as unidades. */
    ABERTURA_CAIXA,
    CONTAGEM,
    TRANSFERENCIA,
    /** Lata aberta para sessões e conversão entre produtos. */
    OUTRO
}
