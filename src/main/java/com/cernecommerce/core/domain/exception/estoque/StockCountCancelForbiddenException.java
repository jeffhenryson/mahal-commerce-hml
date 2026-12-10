package com.cernecommerce.core.domain.exception.estoque;

/** Cancelar contagem de outra pessoa sem ser gerente (403 {@code STOCK_COUNT_CANCEL_FORBIDDEN}). */
public class StockCountCancelForbiddenException extends RuntimeException {
    public StockCountCancelForbiddenException(Long id) {
        super("Só quem iniciou a contagem " + id + " ou o gerente pode cancelá-la");
    }
}
