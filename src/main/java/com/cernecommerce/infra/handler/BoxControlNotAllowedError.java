package com.cernecommerce.infra.handler;

import com.cernecommerce.core.domain.model.estoque.caixa.BoxControlBlock;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

/** 422 BOX_CONTROL_NOT_ALLOWED: o corpo padrão mais o motivo (V223). */
@Schema(description = "O SKU não pode ser controlado por caixas")
public record BoxControlNotAllowedError(
        String message,
        @Schema(description = "Sempre BOX_CONTROL_NOT_ALLOWED") String errorCode,
        Instant timestamp,
        String path,
        String traceId,
        @Schema(description = "CIGARRO, KIT, SO_ESTRUTURA, SESSAO ou LOTE") BoxControlBlock reason
) {
}
