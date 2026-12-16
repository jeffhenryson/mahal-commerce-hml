package com.cernecommerce.adapter.in.dtos.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/**
 * Página de {@code GET /estoque/products}. Mantém o nome do schema que o front já gera
 * ({@code PageResultProductResponseDTO}) e acrescenta o que a busca diz da página (PROMPT_BACKEND_BUSCA_PRODUTOS
 * §3.4).
 */
@Schema(name = "PageResultProductResponseDTO")
public record ProductPageResponseDTO(
        List<ProductResponseDTO> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        @Schema(description = "true quando a busca exata não achou nada e a página veio do fallback tolerante a erro "
                + "de digitação")
        boolean aproximada,
        @Schema(description = "Sinônimos que expandiram alguma palavra da busca, uma vez cada; vazio sem search ou "
                + "sem sinônimo")
        List<SinonimoAplicadoResponseDTO> sinonimosAplicados) {

    public ProductPageResponseDTO {
        sinonimosAplicados = sinonimosAplicados == null ? List.of() : List.copyOf(sinonimosAplicados);
    }

    @Schema(name = "SinonimoAplicado", description = "Um sinônimo que expandiu uma palavra da busca")
    public record SinonimoAplicadoResponseDTO(
            @Schema(example = "narga") String termo,
            @Schema(example = "[\"narguile\"]") List<String> expandiuPara) {
    }
}
