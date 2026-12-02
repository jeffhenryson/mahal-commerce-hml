package com.cernecommerce.core.domain.exception.pdv;

/**
 * PDV-F064 — o pacote do cliente já rendeu as sessões que devia ({@code sessions_per_unit} × unidades) e o
 * operador não confirmou o uso acima do limite ({@code usarAcimaDoLimite}). 409 CUSTOMER_PACKAGE_LIMIT, com
 * {@code usos} e {@code limite} no corpo.
 */
public class CustomerPackageLimitException extends RuntimeException {

    private final long usos;
    private final long limite;

    public CustomerPackageLimitException(Long orderItemId, long usos, long limite) {
        super("Este pacote já foi usado " + usos + " vez(es), de " + limite + " (item " + orderItemId + ")");
        this.usos = usos;
        this.limite = limite;
    }

    public long usos() {
        return usos;
    }

    public long limite() {
        return limite;
    }
}
