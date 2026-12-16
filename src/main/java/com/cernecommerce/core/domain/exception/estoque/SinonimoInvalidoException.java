package com.cernecommerce.core.domain.exception.estoque;

/** Sinônimo de busca fora das regras (PROMPT_BACKEND_BUSCA_PRODUTOS §5): 400 {@code SINONIMO_INVALIDO}. */
public class SinonimoInvalidoException extends RuntimeException {

    public SinonimoInvalidoException(String detalhe) {
        super("Sinônimo inválido: " + detalhe);
    }
}
