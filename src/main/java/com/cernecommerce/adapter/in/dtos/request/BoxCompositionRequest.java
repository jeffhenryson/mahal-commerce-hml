package com.cernecommerce.adapter.in.dtos.request;

import com.cernecommerce.core.domain.model.estoque.caixa.BoxComposition;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.util.List;

/**
 * V224 — como a ENTRADA chegou: caixas fechadas e soltas. {@code Σ boxes + loose} precisa ser a quantidade (400
 * {@code BOX_COMPOSITION_MISMATCH}); cada caixa ≥ 1.
 */
@Schema(name = "BoxComposition", description = "Caixas fechadas (unidades de cada uma) e unidades soltas da entrada")
public record BoxCompositionRequest(
        @Schema(description = "Unidades de cada caixa fechada", example = "[12, 12, 8]") List<Integer> boxes,
        @Schema(description = "Unidades soltas; ausente = 0", example = "0") BigDecimal loose) {

    public BoxComposition toDomain() {
        return new BoxComposition(boxes, loose);
    }
}
