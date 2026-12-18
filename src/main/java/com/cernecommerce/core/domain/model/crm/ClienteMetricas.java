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
 * @param rfm                 nunca nulo; este e os dois seguintes vêm gravados (V242), não da consulta
 * @param intervaloMedianoDias mediana de dias entre compras; nulo com menos de 3 dias de compra
 * @param oportunidade        só na lista com {@code ?oportunidade=}
 * @param limite              limite efetivo do "Marcar": o teto do cliente ou a soma dos canais
 */
public record ClienteMetricas(Long customerId, BigDecimal ltv, long pedidos, BigDecimal ticketMedio,
        Instant ultimaCompraEm, Integer frequenciaDias, String canalPreferido, BigDecimal cashback,
        LocalDate cashbackExpiraEm, BigDecimal cashbackExpiraValor, BigDecimal fiadoAberto,
        BigDecimal fiadoVencido, BigDecimal limite, ClienteRfm rfm,
        Integer intervaloMedianoDias, LocalDate proximaCompraEsperada, DadosOportunidade oportunidade) {

    public ClienteMetricas {
        rfm = rfm == null ? ClienteRfm.SEM_COMPRAS : rfm;
    }

    /** Sem RFM: cliente ainda sem métricas gravadas. */
    public ClienteMetricas(Long customerId, BigDecimal ltv, long pedidos, BigDecimal ticketMedio,
            Instant ultimaCompraEm, Integer frequenciaDias, String canalPreferido, BigDecimal cashback,
            LocalDate cashbackExpiraEm, BigDecimal cashbackExpiraValor, BigDecimal fiadoAberto,
            BigDecimal fiadoVencido, BigDecimal limite) {
        this(customerId, ltv, pedidos, ticketMedio, ultimaCompraEm, frequenciaDias, canalPreferido, cashback,
                cashbackExpiraEm, cashbackExpiraValor, fiadoAberto, fiadoVencido, limite, null, null, null, null);
    }

    public ClienteMetricas com(DadosOportunidade.Detalhes detalhes) {
        return new ClienteMetricas(customerId, ltv, pedidos, ticketMedio, ultimaCompraEm, frequenciaDias,
                canalPreferido, cashback, cashbackExpiraEm, cashbackExpiraValor, fiadoAberto, fiadoVencido, limite,
                rfm, intervaloMedianoDias, proximaCompraEsperada, oportunidade.com(detalhes));
    }
}
