package com.cernecommerce.core.domain.model.estoque.busca;

import java.time.Instant;
import java.util.List;

/**
 * Uma linha do relatório de buscas sem resultado (PROMPT_BACKEND_BUSCA_PRODUTOS §6.2), agrupada pelo termo
 * normalizado.
 *
 * @param termo a forma digitada mais recente
 * @param vezes eventos do termo no período (os dois tipos: cada um é uma busca exata que não achou)
 * @param telas as telas, da que mais registrou para a que menos
 * @param skusClicados dos {@code APROXIMADA_CLICADA}, os mais clicados primeiro
 * @param temSinonimo existe sinônimo com este termo normalizado
 * @param achaHoje a busca exata de hoje (com sinônimos, sem o fallback) já acha algum produto
 */
public record TermoSemResultado(String termo, String termoNorm, long vezes, Instant ultimaVez, List<TelaBusca> telas,
        long aproximadasClicadas, List<String> skusClicados, boolean temSinonimo, boolean achaHoje) {

    public TermoSemResultado {
        telas = telas == null ? List.of() : List.copyOf(telas);
        skusClicados = skusClicados == null ? List.of() : List.copyOf(skusClicados);
    }

    public TermoSemResultado com(boolean temSinonimo, boolean achaHoje) {
        return new TermoSemResultado(termo, termoNorm, vezes, ultimaVez, telas, aproximadasClicadas, skusClicados,
                temSinonimo, achaHoje);
    }
}
