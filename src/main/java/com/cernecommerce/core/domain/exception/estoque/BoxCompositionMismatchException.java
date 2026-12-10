package com.cernecommerce.core.domain.exception.estoque;

/** Composição da entrada que não fecha a quantidade, ou com caixa vazia (400 {@code BOX_COMPOSITION_MISMATCH}). */
public class BoxCompositionMismatchException extends RuntimeException {

    public BoxCompositionMismatchException(String message) {
        super(message);
    }
}
