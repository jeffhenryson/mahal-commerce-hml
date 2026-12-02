package com.cernecommerce.core.domain.model.pedido;

import com.cernecommerce.core.domain.model.pagamento.PaymentMethod;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * O que uma troca faria, sem gravar (PDV UX parte 4: a prévia usa o mesmo plano). Recusa o que a
 * troca recusaria.
 */
public record ExchangePlan(List<RefundPlanLine> lines, Map<Long, BigDecimal> already, OrderItem newItem,
        BigDecimal returnedAmount, BigDecimal newAmount, BigDecimal difference, PaymentMethod method,
        Long sessionId) {
}
