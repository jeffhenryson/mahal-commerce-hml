package com.cernecommerce.core.domain.model.crm;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/**
 * Números de um cliente vindos de pedidos, fiado e cashback, calculados na consulta da lista.
 *
 * @param ltv                 líquido dos pedidos pagos menos o reembolsado por item; zero sem compra
 * @param frequenciaDias      média de dias entre compras, uma por dia; nulo com menos de 3 dias de compra
 * @param canalPreferido      canal com mais pedidos pagos; no empate, o mais recente
 * @param cashbackExpiraEm    próximo dia em que algum saldo vence
 * @param cashbackExpiraValor quanto vence nesse dia, já sem o que foi resgatado
 * @param limite              limite efetivo do "Marcar": o teto do cliente ou a soma dos canais
 */
public record ClienteMetricas(Long customerId, BigDecimal ltv, long pedidos, BigDecimal ticketMedio,
        Instant ultimaCompraEm, Integer frequenciaDias, String canalPreferido, BigDecimal cashback,
        LocalDate cashbackExpiraEm, BigDecimal cashbackExpiraValor, BigDecimal fiadoAberto,
        BigDecimal fiadoVencido, BigDecimal limite) {
}
