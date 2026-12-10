package com.cernecommerce.core.domain.model.crm;

import java.util.List;

/**
 * Tudo sobre a atenção de um cliente.
 *
 * @param atual nulo quando não está marcado agora
 * @param ocorrencias da mais nova para a mais antiga
 * @param remocoes marcações já removidas, da mais nova para a mais antiga
 */
public record AtencaoDetalhe(ClienteAtencao atual, List<ClienteOcorrencia> ocorrencias,
        List<ClienteAtencao> remocoes) {

    public AtencaoDetalhe {
        ocorrencias = List.copyOf(ocorrencias);
        remocoes = List.copyOf(remocoes);
    }
}
