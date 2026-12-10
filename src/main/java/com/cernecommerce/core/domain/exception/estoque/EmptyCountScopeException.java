package com.cernecommerce.core.domain.exception.estoque;

/** O escopo pedido não tem nenhum produto contável (400 {@code STOCK_COUNT_EMPTY_SCOPE}). */
public class EmptyCountScopeException extends RuntimeException {
    public EmptyCountScopeException() {
        super("Nenhum produto contável neste escopo");
    }
}
