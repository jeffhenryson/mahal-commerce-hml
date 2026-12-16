package com.cernecommerce.adapter.in.dtos.response;

import com.cernecommerce.core.domain.model.estoque.busca.SinonimoBusca;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.List;

/** Sinônimo de busca (PROMPT_BACKEND_BUSCA_PRODUTOS §5). */
@Schema(name = "SinonimoBusca")
public record SinonimoBuscaResponseDTO(
        Long id,
        @Schema(description = "Como foi digitado", example = "narga") String termo,
        @Schema(description = "Normalizadas (sem caixa nem acento)", example = "[\"narguile\"]") List<String> expandePara,
        Instant criadoEm,
        String criadoPor) {

    public static SinonimoBuscaResponseDTO de(SinonimoBusca s) {
        return new SinonimoBuscaResponseDTO(s.id(), s.termo(), s.expandePara(), s.criadoEm(), s.criadoPor());
    }
}
