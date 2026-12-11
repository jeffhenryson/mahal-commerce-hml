package com.cernecommerce.core.domain.exception.crm;

/**
 * Parâmetro inválido na lista de clientes ({@code GET /crm/customers}): 400 {@code INVALID_FILTER} com o
 * nome do parâmetro, para o front saber qual filtro da URL descartar.
 */
public class InvalidCustomerFilterException extends IllegalArgumentException {

    private final String param;

    public InvalidCustomerFilterException(String param, String detalhe) {
        super("Filtro inválido em '" + param + "': " + detalhe);
        this.param = param;
    }

    public String param() {
        return param;
    }
}
