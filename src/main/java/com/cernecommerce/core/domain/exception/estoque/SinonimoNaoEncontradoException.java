package com.cernecommerce.core.domain.exception.estoque;

/** Sinônimo inexistente: 404 {@code SINONIMO_NAO_ENCONTRADO}. */
public class SinonimoNaoEncontradoException extends RuntimeException {

    public SinonimoNaoEncontradoException(Long id) {
        super("Sinônimo não encontrado: " + id);
    }
}
