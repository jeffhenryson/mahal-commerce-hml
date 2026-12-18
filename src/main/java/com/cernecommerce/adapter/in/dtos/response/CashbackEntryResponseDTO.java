package com.cernecommerce.adapter.in.dtos.response;

import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;

@Data
public class CashbackEntryResponseDTO {
    private Long id;
    private Long customerId;
    private Long orderId;
    private Long orderItemId;
    /** {@code EARNED}, {@code REDEEMED}, {@code REVERSED} ou {@code EXPIRED}. */
    private String type;
    private BigDecimal amount;
    private Instant availableAt;
    private Instant expiresAt;
    private Long reversesEntryId;
    private Instant createdAt;
    /** V206 — motivo de um lançamento fora do fluxo normal: {@code CUSTOMER_DELETED} ou, sem pedido, {@code BIRTHDAY_GIFT} (V245). */
    @io.swagger.v3.oas.annotations.media.Schema(nullable = true,
            description = "Motivo do lançamento fora do fluxo normal (CUSTOMER_DELETED ou BIRTHDAY_GIFT, que não tem orderId); nulo no fluxo normal.")
    private String reason;
    /** V232 — o motivo que o admin escreveu ao revogar o ganho; só no REVERSED da revogação manual. */
    @io.swagger.v3.oas.annotations.media.Schema(nullable = true,
            description = "Motivo escrito pelo admin na revogação manual; nulo nos demais lançamentos.")
    private String revokeReason;
}
