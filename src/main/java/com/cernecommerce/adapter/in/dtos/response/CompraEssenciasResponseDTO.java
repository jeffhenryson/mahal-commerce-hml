package com.cernecommerce.adapter.in.dtos.response;

import com.cernecommerce.core.ports.in.EssenciaClienteUseCase.CompraEssencias;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/** PDV-F064 — "buscar pela compra": o pedido do cupom, o dono dele e as essências que valem na sessão. */
@Schema(description = "Pedido achado pelo número e as essências de sessão dele (PDV-F064)")
public record CompraEssenciasResponseDTO(
        Long orderId,
        String orderNumber,
        @Schema(description = "Status do pedido; fora de CONCLUIDO a lista vem vazia") String status,
        @Schema(description = "Dono do pedido; nulo na compra anônima", nullable = true) Long customerId,
        @Schema(description = "Nome do dono; nulo na compra anônima", nullable = true) String customerName,
        @Schema(description = "Com dono: todas as essências do cliente. Anônimo: só as deste pedido, que valem "
                + "em qualquer mesa") List<EssenciaCompradaResponseDTO> essencias) {

    public static CompraEssenciasResponseDTO of(CompraEssencias c) {
        return new CompraEssenciasResponseDTO(c.orderId(), c.orderNumber(), c.status(), c.customerId(),
                c.customerName(), c.essencias().stream().map(EssenciaCompradaResponseDTO::of).toList());
    }
}
