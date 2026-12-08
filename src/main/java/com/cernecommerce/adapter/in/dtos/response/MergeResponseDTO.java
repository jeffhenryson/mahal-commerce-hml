package com.cernecommerce.adapter.in.dtos.response;

import io.swagger.v3.oas.annotations.media.Schema;

/** EST-F057 — resultado da mesclagem de categoria ou marca. */
@Schema(description = "Resultado da mesclagem de categoria ou marca")
public record MergeResponseDTO(
        @Schema(description = "Quantos produtos passaram para o alvo (vinculados pelo id e legados só com o "
                + "nome da origem)", example = "14")
        int produtosMovidos) {
}
