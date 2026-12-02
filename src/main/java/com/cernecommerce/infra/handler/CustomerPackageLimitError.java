package com.cernecommerce.infra.handler;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

/** 409 CUSTOMER_PACKAGE_LIMIT (PDV-F064): o corpo padrão mais os usos e o limite do pacote do cliente. */
@Schema(description = "O pacote de essência do cliente já chegou ao limite de usos")
public record CustomerPackageLimitError(
        String message,
        @Schema(description = "Sempre CUSTOMER_PACKAGE_LIMIT") String errorCode,
        Instant timestamp,
        String path,
        String traceId,
        @Schema(description = "Usos não estornados do pacote") long usos,
        @Schema(description = "sessions_per_unit × unidades compradas (menos as reembolsadas)") long limite
) {
}
