package com.cernecommerce.core.domain.exception.pedido;

/**
 * PDV UX parte 4 — o pedido não aceita vincular ou trocar o cliente: está cancelado ou reembolsado por
 * inteiro, tem parte marcada (o marcado é do cliente anterior) ou usou cashback do cliente anterior.
 * Vira 409 {@code ORDER_NOT_ELIGIBLE}.
 */
public class OrderNotEligibleException extends RuntimeException {

    public OrderNotEligibleException(Long orderId, String reason) {
        super("O pedido " + orderId + " não aceita troca de cliente: " + reason + ".");
    }
}
