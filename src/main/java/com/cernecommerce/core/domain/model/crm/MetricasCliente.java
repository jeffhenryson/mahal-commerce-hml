package com.cernecommerce.core.domain.model.crm;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/**
 * O que se guarda de cada cliente (V242), derivado dos pedidos pagos. Saldo de cashback e fiado vencido ficam de
 * fora de propósito: mudam com o tempo e por outros fluxos.
 *
 * @param ticketMedio          de toda a história, como na lista
 * @param intervaloMedianoDias mediana entre dias distintos de compra; nulo com menos de 3
 */
public record MetricasCliente(Long customerId, Instant primeiraCompraEm, BigDecimal primeiroPedidoValor,
        Instant ultimaCompraEm, int pedidos12m, BigDecimal gasto12m, BigDecimal gasto90d, BigDecimal ticketMedio,
        Integer intervaloMedianoDias, LocalDate proximaCompraEsperada, Integer r, Integer f, Integer m,
        SegmentoRfm segmento) {
}
