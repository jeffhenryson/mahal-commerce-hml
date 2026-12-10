package com.cernecommerce.core.domain.exception.estoque;

/** Composição em caixas para um SKU que não é controlado por caixas (422 {@code BOX_CONTROL_DISABLED}). */
public class BoxControlDisabledException extends RuntimeException {

    public BoxControlDisabledException(String sku) {
        super("O SKU " + sku + " não é controlado por caixas");
    }
}
