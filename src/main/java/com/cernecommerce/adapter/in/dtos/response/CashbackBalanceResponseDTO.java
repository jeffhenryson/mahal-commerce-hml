package com.cernecommerce.adapter.in.dtos.response;

import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;

@Data
public class CashbackBalanceResponseDTO {
    private BigDecimal available;
    private BigDecimal pending;
    private BigDecimal expiringSoon;
    /** Fatia C das fichas: o vencimento mais próximo do que ainda pode vencer; nulo se não houver. */
    private Instant nextExpiryAt;
    /** O valor que vence no mesmo dia da loja que {@code nextExpiryAt}. */
    private BigDecimal nextExpiryAmount;
}
