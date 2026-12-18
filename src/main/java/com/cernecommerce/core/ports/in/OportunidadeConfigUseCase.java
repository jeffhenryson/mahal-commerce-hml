package com.cernecommerce.core.ports.in;

import com.cernecommerce.core.domain.model.crm.ConfigOportunidades;

import java.util.Map;

/** Limites, textos e presente das oportunidades do CRM. */
public interface OportunidadeConfigUseCase {

    ConfigOportunidades ler();

    /**
     * Limites e presente são trocados inteiros; modelo que não veio continua como estava.
     *
     * @throws com.cernecommerce.core.domain.exception.crm.ConfigOportunidadesInvalidaException se algo não serve
     */
    Salva salvar(ConfigOportunidades nova, String username);

    /** @param mudancas para a auditoria; vazio se nada mudou */
    record Salva(ConfigOportunidades config, Map<String, Object> mudancas) {
    }
}
