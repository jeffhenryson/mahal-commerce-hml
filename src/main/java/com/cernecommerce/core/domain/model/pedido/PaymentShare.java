package com.cernecommerce.core.domain.model.pedido;

import com.cernecommerce.core.domain.model.pagamento.OrderPayment;

import java.math.BigDecimal;

/** A parte de uma linha de pagamento do pedido num estorno. */
public record PaymentShare(OrderPayment payment, BigDecimal amount) {
}
