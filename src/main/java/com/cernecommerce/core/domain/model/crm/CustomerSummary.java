package com.cernecommerce.core.domain.model.crm;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * O cliente com o que vem de outros domínios (pendência 8): LTV e pedidos pagos, cashback
 * disponível e tags. Montado em lote para a página inteira.
 *
 * @param ltv soma do líquido dos pedidos pagos, menos o reembolsado; zero quando nunca comprou
 * @param ultimaCompraEm nulo quando nunca comprou
 * @param metricas os mesmos números mais canal, frequência, fiado e vencimento do cashback
 * @param duplicado só na lista de possíveis duplicados
 * @param ultimoContato nulo quando nunca foi contatado
 */
public record CustomerSummary(Customer customer, List<String> tags, BigDecimal ltv, long pedidosCount,
        BigDecimal ticketMedio, Instant ultimaCompraEm, BigDecimal cashback, ClienteMetricas metricas,
        DetectorDuplicados.Duplicado duplicado, UltimoContato ultimoContato) {

    public CustomerSummary {
        tags = tags == null ? List.of() : List.copyOf(tags);
    }

    public CustomerSummary(Customer customer, List<String> tags, BigDecimal ltv, long pedidosCount,
            BigDecimal ticketMedio, Instant ultimaCompraEm, BigDecimal cashback) {
        this(customer, tags, ltv, pedidosCount, ticketMedio, ultimaCompraEm, cashback, null, null, null);
    }

    public static CustomerSummary of(Customer customer, List<String> tags, ClienteMetricas m,
            DetectorDuplicados.Duplicado duplicado, UltimoContato ultimoContato) {
        return new CustomerSummary(customer, tags, m.ltv(), m.pedidos(), m.ticketMedio(), m.ultimaCompraEm(),
                m.cashback(), m, duplicado, ultimoContato);
    }
}
