package com.cernecommerce.core.domain.exception.estoque;

/**
 * Apelido de produto fora das regras (PROMPT_BACKEND_BUSCA_PRODUTOS §4): 400 {@code ALIAS_INVALIDO}, com a
 * mensagem dizendo qual apelido e por quê.
 */
public class AliasInvalidoException extends RuntimeException {

    public AliasInvalidoException(String detalhe) {
        super("Apelido inválido: " + detalhe);
    }
}
