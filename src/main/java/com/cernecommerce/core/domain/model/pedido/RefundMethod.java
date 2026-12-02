package com.cernecommerce.core.domain.model.pedido;

/**
 * PDV UX parte 4 — como o dinheiro de um reembolso volta ao cliente.
 */
public enum RefundMethod {
    /** Rateado pelas formas em que o pedido foi pago (o comportamento de sempre). */
    ORIGINAL,
    /**
     * Tudo pela gaveta do caixa aberto de quem estorna, qualquer que tenha sido a forma original. A
     * parte marcada continua abatendo o marcado.
     */
    DINHEIRO
}
