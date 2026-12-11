package com.cernecommerce.adapter.out.persistence.repository;

import java.util.stream.Collectors;

/**
 * Regra única do CRM para "pedido pago" e para o valor dele, em SQL. Espera os aliases {@code o}
 * ({@code sales_order}) e {@code rb} ({@link #REEMBOLSOS}).
 */
final class PedidoPagoSql {

    static final String STATUS = CustomerInsightsRepositoryImpl.PAID_STATUSES.stream()
            .collect(Collectors.joining("','", "('", "')"));

    /** Valor devolvido por pedido. Inclui a peça devolvida numa troca: a nova já foi somada ao pedido. */
    static final String REEMBOLSOS = "(SELECT r.order_id, SUM(r.amount) AS valor FROM order_item_refund r"
            + " GROUP BY r.order_id)";

    /**
     * Líquido do pedido menos o reembolso parcial, que não muda {@code net_amount}. O valor reembolsado inclui
     * a parte que o cliente pagou com cashback e {@code net_amount} não: desconta só a proporção em dinheiro.
     */
    static final String LIQUIDO = "CASE WHEN rb.valor IS NULL OR o.net_amount <= 0 THEN o.net_amount"
            + " ELSE GREATEST(o.net_amount - ROUND(rb.valor * o.net_amount"
            + " / (o.net_amount + o.cashback_redeemed), 2), 0) END";

    private PedidoPagoSql() {
    }
}
