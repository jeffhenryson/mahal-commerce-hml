package com.cernecommerce.core.domain.exception.estoque;

/** Já existe outro sinônimo com o mesmo termo normalizado: 409 {@code SINONIMO_DUPLICADO}. */
public class SinonimoDuplicadoException extends RuntimeException {

    public SinonimoDuplicadoException(String termo) {
        super("Já existe um sinônimo para \"" + termo + "\"");
    }
}
