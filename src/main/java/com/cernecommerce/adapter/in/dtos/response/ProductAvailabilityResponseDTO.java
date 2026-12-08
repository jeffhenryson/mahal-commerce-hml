package com.cernecommerce.adapter.in.dtos.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * EST-F058 — se um SKU e um código de barras estão livres para cadastro. Considera produto,
 * variação e arquivados (que continuam reservando os dois).
 */
@Schema(description = "Disponibilidade de SKU e código de barras para cadastro, arquivados incluídos")
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ProductAvailabilityResponseDTO(
        @Schema(description = "Resultado do SKU; ausente quando `sku` não foi consultado") Item sku,
        @Schema(description = "Resultado do código de barras; ausente quando `barcode` não foi consultado")
        Item barcode) {

    @Schema(name = "ProductAvailabilityItem", description = "Resultado de um valor consultado")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Item(
            @Schema(description = "true se o valor pode ser usado num cadastro novo") boolean livre,
            @Schema(description = "Quem já usa o valor; ausente quando livre") UsadoPor usadoPor) {
    }

    @Schema(description = "Produto ou variação que já usa o valor")
    public record UsadoPor(
            @Schema(description = "SKU que usa o valor: o da variação, quando é ela", example = "ESS-ZOMO-MENTA")
            String sku,
            @Schema(description = "Nome do produto (pai)", example = "Essência Zomo 50g") String nome,
            @Schema(description = "true se o produto está arquivado (EST-F054)") boolean arquivado) {
    }
}
