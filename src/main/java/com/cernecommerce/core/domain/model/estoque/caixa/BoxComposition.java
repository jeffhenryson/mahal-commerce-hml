package com.cernecommerce.core.domain.model.estoque.caixa;

import com.cernecommerce.core.domain.exception.estoque.BoxCompositionMismatchException;

import java.math.BigDecimal;
import java.util.List;

/**
 * Como uma ENTRADA chegou: {@code boxes} caixas fechadas (unidades de cada uma) e {@code loose} unidades soltas.
 * {@code Σ boxes + loose} precisa ser a quantidade da entrada (400 {@code BOX_COMPOSITION_MISMATCH}).
 */
public record BoxComposition(List<Integer> boxes, BigDecimal loose) {

    public BoxComposition {
        if (boxes == null) {
            throw new BoxCompositionMismatchException("boxes é obrigatório na composição");
        }
        for (Integer units : boxes) {
            if (units == null || units < 1) {
                throw new BoxCompositionMismatchException("cada caixa precisa ter pelo menos 1 unidade");
            }
        }
        boxes = List.copyOf(boxes);
        loose = loose == null ? BigDecimal.ZERO : loose;
        if (loose.signum() < 0) {
            throw new BoxCompositionMismatchException("unidades soltas não podem ser negativas");
        }
    }

    public BigDecimal total() {
        return loose.add(BigDecimal.valueOf(boxes.stream().mapToLong(Integer::longValue).sum()));
    }

    /** Recusa a composição que não fecha a quantidade da entrada. */
    public void exigirTotal(BigDecimal quantity) {
        if (quantity == null || total().compareTo(quantity) != 0) {
            throw new BoxCompositionMismatchException("a composição soma " + total().stripTrailingZeros()
                    .toPlainString() + " e a entrada é de " + (quantity == null ? "?"
                    : quantity.stripTrailingZeros().toPlainString()));
        }
    }
}
