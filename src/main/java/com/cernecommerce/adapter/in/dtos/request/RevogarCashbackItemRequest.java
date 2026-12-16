package com.cernecommerce.adapter.in.dtos.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

/** Fatia C das fichas: na revogação de um ganho só, o motivo é opcional. */
public record RevogarCashbackItemRequest(
        @Size(min = 3, max = 200) @Schema(description = "Opcional; se vier, de 3 a 200 caracteres", nullable = true)
        String motivo) {
}
