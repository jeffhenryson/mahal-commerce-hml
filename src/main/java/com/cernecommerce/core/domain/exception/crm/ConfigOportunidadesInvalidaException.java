package com.cernecommerce.core.domain.exception.crm;

/** Configuração das oportunidades fora das faixas: 400 {@code VALIDATION_ERROR}, com o campo na mensagem. */
public class ConfigOportunidadesInvalidaException extends RuntimeException {

    public ConfigOportunidadesInvalidaException(String mensagem) {
        super(mensagem);
    }
}
