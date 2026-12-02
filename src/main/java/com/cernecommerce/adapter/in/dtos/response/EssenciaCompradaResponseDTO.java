package com.cernecommerce.adapter.in.dtos.response;

import com.cernecommerce.core.ports.in.EssenciaClienteUseCase.EssenciaComprada;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

/** PDV-F064 — uma essência de sessão que o cliente comprou e pode trazer para a sessão. */
@Schema(description = "Essência de sessão comprada pelo cliente (PDV-F064)")
public record EssenciaCompradaResponseDTO(
        Long orderId,
        String orderNumber,
        @Schema(description = "O que vai em pedidoItemId no POST …/sessoes") Long orderItemId,
        String sku,
        String sabor,
        String marca,
        @Schema(nullable = true) String peso,
        @Schema(description = "Faixa da ficha do sabor; nula se a essência não tem faixa", nullable = true) Long tierId,
        @Schema(description = "Conclusão do pedido") Instant compradaEm,
        @Schema(description = "Unidades que continuam do cliente: compradas menos reembolsadas") int quantidade,
        @Schema(description = "Usos não estornados") long usos,
        @Schema(description = "sessions_per_unit × quantidade; nulo sem \"rende\"", nullable = true) Long limiteUsos,
        @Schema(description = "O uso não estornado mais recente", nullable = true) Instant ultimoUso) {

    public static EssenciaCompradaResponseDTO of(EssenciaComprada e) {
        return new EssenciaCompradaResponseDTO(e.orderId(), e.orderNumber(), e.orderItemId(), e.sku(), e.sabor(),
                e.marca(), e.peso(), e.tierId(), e.compradaEm(), e.quantidade(), e.usos(), e.limiteUsos(),
                e.ultimoUso());
    }
}
