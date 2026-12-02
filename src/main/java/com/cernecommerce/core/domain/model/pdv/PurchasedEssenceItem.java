package com.cernecommerce.core.domain.model.pdv;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * PDV-F064 — um item de pedido visto como pacote de essência que o cliente pode trazer para a sessão: o
 * dono do pedido, o status, quanto foi comprado e quanto voltou em reembolso.
 *
 * @param customerId       dono atual do pedido ({@code sales_order.customer_id}, já trocado pelo vínculo)
 * @param orderStatus      nome de {@code OrderStatus}
 * @param refundedQuantity soma dos estornos do item (zero sem nenhum)
 */
public record PurchasedEssenceItem(Long orderId, String orderNumber, Long orderItemId, Long customerId,
        String orderStatus, String sku, BigDecimal quantity, BigDecimal refundedQuantity, Instant concludedAt) {

    public PurchasedEssenceItem {
        refundedQuantity = refundedQuantity == null ? BigDecimal.ZERO : refundedQuantity;
    }

    /** Unidades que continuam do cliente: compradas menos reembolsadas. */
    public BigDecimal remainingQuantity() {
        return quantity.subtract(refundedQuantity);
    }
}
