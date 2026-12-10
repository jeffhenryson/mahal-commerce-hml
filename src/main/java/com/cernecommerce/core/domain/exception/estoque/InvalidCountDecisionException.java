package com.cernecommerce.core.domain.exception.estoque;

/**
 * Decisão da revisão que não pode ser aplicada (400 {@code INVALID_COUNT_DECISION}): aprovar sem motivo, "Outro"
 * sem texto, aprovar item que não foi contado.
 */
public class InvalidCountDecisionException extends RuntimeException {
    public InvalidCountDecisionException(String message) {
        super(message);
    }
}
