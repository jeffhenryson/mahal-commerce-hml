package com.cernecommerce.core.domain.model.pedido;

import java.math.BigDecimal;
import java.util.List;

/**
 * O que um estorno faria, sem gravar nada: as unidades, o valor, a parte de cada linha de
 * pagamento e o caixa de onde sai. O estorno e a prévia (PDV UX parte 4) usam o mesmo plano, por
 * isso a prévia mostra o que a gravação faz e recusa o que ela recusaria.
 */
public record RefundPlan(List<RefundPlanLine> lines, boolean completes, BigDecimal requested,
        BigDecimal cashPart, Long refundSessionId, List<PaymentShare> shares, RefundMethod refundMethod,
        List<Long> zeroedItems) {
}
