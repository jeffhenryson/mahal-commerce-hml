package com.cernecommerce.core.domain.exception.estoque;

/**
 * Parâmetro inválido na lista do catálogo ({@code GET /estoque/products}): 400 {@code INVALID_FILTER}
 * com o nome do parâmetro, para o front saber qual filtro da URL descartar.
 */
public class InvalidCatalogFilterException extends RuntimeException {

    private final String param;

    public InvalidCatalogFilterException(String param, String detalhe) {
        super("Filtro inválido em '" + param + "': " + detalhe);
        this.param = param;
    }

    public String param() {
        return param;
    }
}
