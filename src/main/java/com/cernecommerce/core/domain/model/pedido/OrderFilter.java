package com.cernecommerce.core.domain.model.pedido;

import java.time.Instant;

/**
 * Filtros da listagem de pedidos do administrador. Todos opcionais; {@code from}/{@code to} incidem
 * sobre {@code createdAt}, inclusivos.
 *
 * <p>PDV-F026 acrescentou {@code sessionId}, {@code comandaId} e {@code orderNumber}: a aba Caixas e o
 * detalhe da movimentação de estoque achavam o pedido por janela de tempo e filtravam no cliente.</p>
 *
 * <p>{@code produto} (fatia B do CRM): texto procurado, sem acento, no nome congelado do item, no SKU, no nome
 * atual do produto ou do pai da variação e no nome da faixa da sessão.</p>
 */
public record OrderFilter(SalesChannel channel, OrderStatus status, Long customerId, Instant from, Instant to,
        Long sessionId, Long comandaId, String orderNumber, String produto) {

    /** Tamanho aceito em {@link #produto} (CRM fichas, fatia B). */
    public static final int PRODUTO_MIN = 2;
    public static final int PRODUTO_MAX = 80;

    public OrderFilter {
        orderNumber = orderNumber == null || orderNumber.isBlank() ? null : orderNumber.trim();
        produto = produto == null || produto.isBlank() ? null : produto.trim();
    }

    public OrderFilter(SalesChannel channel, OrderStatus status, Long customerId, Instant from, Instant to,
            Long sessionId, Long comandaId, String orderNumber) {
        this(channel, status, customerId, from, to, sessionId, comandaId, orderNumber, null);
    }

    public static OrderFilter of(SalesChannel channel, OrderStatus status, Long customerId, Instant from,
            Instant to) {
        return new OrderFilter(channel, status, customerId, from, to, null, null, null);
    }
}
