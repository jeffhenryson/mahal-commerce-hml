package com.cernecommerce.core.domain.exception.estoque;

/** Caixa inexistente, de outro SKU ou de outro depósito (404 {@code STOCK_BOX_NOT_FOUND}). */
public class StockBoxNotFoundException extends RuntimeException {

    public StockBoxNotFoundException(String sku, Long id) {
        super("Caixa " + id + " de " + sku + " não encontrada");
    }
}
