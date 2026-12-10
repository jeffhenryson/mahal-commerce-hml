package com.cernecommerce.core.domain.exception.estoque;

/** "Abrir a mais antiga" sem caixa fechada no depósito (409 {@code NO_CLOSED_BOX}). */
public class NoClosedBoxException extends RuntimeException {

    public NoClosedBoxException(String sku, String warehouseCode) {
        super("Não há caixa fechada de " + sku + " no depósito " + warehouseCode);
    }
}
