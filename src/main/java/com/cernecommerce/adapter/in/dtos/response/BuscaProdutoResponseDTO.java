package com.cernecommerce.adapter.in.dtos.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.util.List;

/** O que a busca diz de um produto da lista (PROMPT_BACKEND_BUSCA_PRODUTOS §3.4). Nulo sem {@code search}. */
@Schema(name = "BuscaProduto", description = "Nota, variação casada e termos casados do produto na busca")
public record BuscaProdutoResponseDTO(
        @Schema(description = "6 código exato (SKU/EAN do produto ou de uma variação); 5 o nome começa com o termo; "
                + "4 o nome contém o termo; 3 todas as palavras no nome; 2 alguma palavra só fora do nome; 1 só pelo "
                + "fallback aproximado", example = "2")
        int nota,
        @Schema(description = "A variação que justificou o resultado quando o nome não tem todas as palavras; nula "
                + "quando tem")
        VariacaoCasadaResponseDTO variacaoCasada,
        @Schema(description = "Termos normalizados que casaram, já com a raiz (o que vai em negrito)",
                example = "[\"laranja\"]")
        List<String> termosCasados) {

    @Schema(name = "BuscaVariacaoCasada", description = "Variação que casou com a busca")
    public record VariacaoCasadaResponseDTO(
            @Schema(example = "LUKY-LARANJA") String sku,
            @Schema(description = "Valores dos atributos, sem o hex da cor, juntos por \" · \"",
                    example = "Laranja · 50 g") String rotulo,
            @Schema(description = "Saldo no armazém da lista (warehouseCode/depositoId, senão o padrão)",
                    example = "9") BigDecimal estoque) {
    }
}
