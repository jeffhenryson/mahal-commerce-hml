package com.cernecommerce.core.domain.exception.estoque;

/** O que veio no {@code PUT} do item não serve ao tipo dele (400 {@code INVALID_COUNT_ITEM}). */
public class InvalidCountItemException extends RuntimeException {
    public InvalidCountItemException(String message) {
        super(message);
    }
}
