package com.cernecommerce.adapter.in.dtos.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.Map;

/** Cria ou troca um segmento salvo. */
public record SegmentoSalvoRequest(
        @NotBlank @Size(max = 100) String nome,
        @Size(max = 300) String descricao,
        @Schema(description = "Os parâmetros de GET /crm/customers, com os mesmos nomes e valores, menos page, size, "
                + "sort e direction. Valor: texto, número, true/false ou lista. Ao menos um filtro",
                example = "{\"semComprarDias\": 60, \"pedidosMin\": 3, \"canal\": [\"BALCAO\"]}")
        @NotNull Map<String, Object> criterios) {
}
