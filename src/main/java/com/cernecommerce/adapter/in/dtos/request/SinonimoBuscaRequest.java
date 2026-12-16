package com.cernecommerce.adapter.in.dtos.request;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/**
 * Cadastro e edição de sinônimo de busca (PROMPT_BACKEND_BUSCA_PRODUTOS §5). As regras são do domínio
 * ({@code SinonimoBusca}), para o erro sair como {@code SINONIMO_INVALIDO} e não como {@code VALIDATION_ERROR}.
 */
@Schema(name = "SinonimoBuscaRequest")
public record SinonimoBuscaRequest(
        @Schema(description = "Uma palavra, de 1 a 60 caracteres", example = "narga") String termo,
        @Schema(description = "De 1 a 10 expansões, cada uma de 1 a 60 caracteres; gravadas normalizadas",
                example = "[\"narguilé\"]") List<String> expandePara) {
}
