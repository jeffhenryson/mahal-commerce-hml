package com.cernecommerce.core.domain.exception.estoque;

import com.cernecommerce.core.domain.model.estoque.caixa.BoxControlBlock;

/** O SKU não pode ser controlado por caixas (422 {@code BOX_CONTROL_NOT_ALLOWED}, com {@code reason}). */
public class BoxControlNotAllowedException extends RuntimeException {

    private final transient BoxControlBlock reason;

    public BoxControlNotAllowedException(String sku, BoxControlBlock reason) {
        super("O SKU " + sku + " não pode ser controlado por caixas (" + reason + ")");
        this.reason = reason;
    }

    public BoxControlBlock getReason() {
        return reason;
    }
}
