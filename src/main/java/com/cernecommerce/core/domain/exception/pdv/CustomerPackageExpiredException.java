package com.cernecommerce.core.domain.exception.pdv;

/**
 * PDV-F064 — a compra do pacote passou da validade configurada
 * ({@code SessionSettings#essenciaClienteValidadeDias}). 400 CUSTOMER_PACKAGE_EXPIRED.
 */
public class CustomerPackageExpiredException extends RuntimeException {

    public CustomerPackageExpiredException(Long orderItemId, int validadeDias) {
        super("O pacote do item " + orderItemId + " passou da validade de " + validadeDias + " dias");
    }
}
