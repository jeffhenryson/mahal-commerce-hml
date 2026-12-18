package com.cernecommerce.core.domain.model.crm;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Cortes do dia (percentis 20, 40, 60 e 80 da base ativa), em ordem crescente.
 *
 * @param recencia        dias desde a última compra
 * @param frequencia      pedidos em 12 meses
 * @param monetario       gasto líquido em 12 meses
 * @param ticketMedioLoja gasto por pedido da base inteira em 12 meses; zero sem venda
 */
public record CortesRfm(List<BigDecimal> recencia, List<BigDecimal> frequencia, List<BigDecimal> monetario,
        BigDecimal ticketMedioLoja, Instant calculadoEm) {

    public CortesRfm {
        recencia = List.copyOf(recencia);
        frequencia = List.copyOf(frequencia);
        monetario = List.copyOf(monetario);
    }

    /** Nota de 1 a 5: quanto maior o valor, maior a nota. Valores iguais recebem sempre a mesma. */
    static int nota(BigDecimal valor, List<BigDecimal> cortes) {
        return 1 + (int) cortes.stream().filter(corte -> corte.compareTo(valor) < 0).count();
    }

    int notaR(long dias) {
        return 6 - nota(BigDecimal.valueOf(dias), recencia);
    }

    int notaF(long pedidos) {
        return nota(BigDecimal.valueOf(pedidos), frequencia);
    }

    int notaM(BigDecimal gasto) {
        return nota(gasto, monetario);
    }
}
