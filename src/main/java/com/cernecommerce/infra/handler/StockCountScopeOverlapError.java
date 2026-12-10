package com.cernecommerce.infra.handler;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

/** 409 STOCK_COUNT_SCOPE_OVERLAP: o corpo padrão mais a contagem que já cobre os SKUs (V225). */
@Schema(description = "Outra contagem aberta ou em revisão já cobre parte destes produtos")
public record StockCountScopeOverlapError(
        String message,
        @Schema(description = "Sempre STOCK_COUNT_SCOPE_OVERLAP") String errorCode,
        Instant timestamp,
        String path,
        String traceId,
        Long countId,
        Integer displayNumber
) {
}
