package com.cernecommerce.infra.handler;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

/** 404 de cliente: o corpo padrão de {@link ApiError} mais quem ficou no lugar, se o cadastro foi mesclado (V241). */
@Schema(description = "Cliente não encontrado — com mergedInto quando o cadastro foi mesclado em outro")
public record CustomerNotFoundError(
        @Schema(description = "Mensagem de erro legível") String message,
        @Schema(description = "Sempre CUSTOMER_NOT_FOUND") String errorCode,
        @Schema(description = "Momento em que o erro ocorreu") Instant timestamp,
        @Schema(description = "Caminho da requisição que gerou o erro") String path,
        @Schema(description = "ID de rastreabilidade para correlação de logs") String traceId,
        @Schema(description = "Id do cliente que absorveu este cadastro. Ausente quando não houve mescla",
                nullable = true)
        @JsonInclude(JsonInclude.Include.NON_NULL) Long mergedInto
) {
}
