package com.cernecommerce.adapter.in.dtos.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Fatia C das fichas: o motivo é obrigatório na revogação do pedido inteiro. */
public record RevogarCashbackPedidoRequest(
        @NotBlank @Size(min = 3, max = 200) @Schema(description = "Por que o cashback foi revogado (3 a 200)")
        String motivo) {
}
