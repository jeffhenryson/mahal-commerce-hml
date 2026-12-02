package com.cernecommerce.core.domain.model.pdv;

/**
 * PDV-F064 — o pedido achado pelo número (o do cupom), na "busca pela compra" da essência do cliente.
 *
 * @param customerId   dono do pedido; nulo na compra anônima
 * @param customerName nome do dono; nulo na compra anônima
 */
public record PurchaseLookup(Long orderId, String orderNumber, String status, Long customerId,
        String customerName) {
}
