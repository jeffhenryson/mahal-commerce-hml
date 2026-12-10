package com.cernecommerce.core.domain.exception.estoque;

import com.cernecommerce.core.domain.model.estoque.caixa.StockBoxStatus;

/** Só se abre caixa {@code FECHADA} (409 {@code BOX_NOT_CLOSED}). */
public class BoxNotClosedException extends RuntimeException {

    public BoxNotClosedException(String code, StockBoxStatus status) {
        super("A caixa " + code + " não está fechada (" + status + ")");
    }
}
