package com.cernecommerce.core.domain.model.estoque.busca;

import java.math.BigDecimal;
import java.util.List;

/**
 * O que a busca diz de um produto da lista (PROMPT_BACKEND_BUSCA_PRODUTOS §3.4). Só existe quando há
 * {@code search}.
 *
 * @param nota           a nota de relevância, de 1 a 6 ({@link CasamentoDaBusca})
 * @param variacaoCasada a variação que justificou o resultado quando o nome não tem todas as palavras; nula
 *                       quando o nome tem
 * @param termosCasados  termos normalizados que casaram, já com a raiz (o que o front põe em negrito)
 */
public record BuscaDoItem(int nota, VariacaoCasada variacaoCasada, List<String> termosCasados) {

    public BuscaDoItem {
        termosCasados = termosCasados == null ? List.of() : List.copyOf(termosCasados);
    }

    /**
     * @param rotulo  valores dos atributos da variação, sem o hex da cor, juntos por " · "
     * @param estoque saldo da variação no armazém da lista (todos os armazéns, sem armazém)
     */
    public record VariacaoCasada(String sku, String rotulo, BigDecimal estoque) {
    }
}
