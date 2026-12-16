package com.cernecommerce.adapter.in.dtos.request;

import io.swagger.v3.oas.annotations.media.Schema;

/** Evento de busca mandado pelo front, com debounce (PROMPT_BACKEND_BUSCA_PRODUTOS §6.1). */
@Schema(name = "EventoBuscaRequest")
public record EventoBuscaRequest(
        @Schema(description = "O termo final digitado (até 100 caracteres; o resto é cortado)",
                example = "piteira gorrila") String termo,
        @Schema(description = "CATALOGO, PDV, SKU_SELECT, KIT, NFE, AJUSTE, CONTAGEM, PROMOCAO ou ESSENCIAS",
                example = "CATALOGO") String tela,
        @Schema(description = "SEM_RESULTADO ou APROXIMADA_CLICADA", example = "SEM_RESULTADO") String tipo,
        @Schema(description = "Quantos resultados a tela mostrou", example = "0") Integer resultados,
        @Schema(description = "SKU clicado, no APROXIMADA_CLICADA", example = "PIT-01") String sku) {
}
