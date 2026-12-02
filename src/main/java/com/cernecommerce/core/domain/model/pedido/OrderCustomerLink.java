package com.cernecommerce.core.domain.model.pedido;

import java.time.Instant;

/**
 * PDV UX parte 4 — o cliente do pedido foi vinculado ({@code fromCustomerId} nulo: venda anônima) ou
 * trocado depois da venda. Append-only: o histórico inteiro fica, o último dá o "vinculado por X em".
 */
public record OrderCustomerLink(Long id, Long orderId, Long fromCustomerId, Long toCustomerId, String username,
        Instant createdAt) {

    public OrderCustomerLink {
        if (orderId == null || toCustomerId == null) {
            throw new IllegalArgumentException("orderId e toCustomerId são obrigatórios");
        }
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("username é obrigatório");
        }
        if (createdAt == null) {
            throw new IllegalArgumentException("createdAt é obrigatório");
        }
    }

    public static OrderCustomerLink register(Long orderId, Long fromCustomerId, Long toCustomerId, String username,
            Instant at) {
        return new OrderCustomerLink(null, orderId, fromCustomerId, toCustomerId, username, at);
    }
}
