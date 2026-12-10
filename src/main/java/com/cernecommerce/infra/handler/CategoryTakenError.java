package com.cernecommerce.infra.handler;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.List;

/** 409 CATEGORY_TAKEN: o corpo padrão mais as categorias que já são de outra pessoa (V225). */
@Schema(description = "Categoria já assumida por outra pessoa na contagem dividida")
public record CategoryTakenError(
        String message,
        @Schema(description = "Sempre CATEGORY_TAKEN") String errorCode,
        Instant timestamp,
        String path,
        String traceId,
        List<Long> categories
) {
}
