package com.cernecommerce.core.domain.model.crm;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * A base no quadro R × F. NOVOS e PERDIDOS ficam fora das células e aparecem só em {@code segmentos}, para os números
 * baterem com a lista.
 *
 * @param atualizadoEm quando os cortes foram calculados; nulo antes da primeira rodada
 * @param celulas      sempre 25, com zeros
 * @param segmentos    todos, com zeros; a soma é o total da base
 */
public record MatrizRfm(Instant atualizadoEm, List<Celula> celulas, List<Segmento> segmentos) {

    /** @param gasto em 12 meses */
    public record Celula(int r, int f, long clientes, BigDecimal gasto, SegmentoRfm segmento) {
    }

    public record Segmento(SegmentoRfm segmento, long clientes) {
    }

    /** O segmento do fim do mês {@code yyyy-MM}; no mês corrente, o atual. */
    public record MesRfm(String mes, SegmentoRfm segmento) {
    }
}
