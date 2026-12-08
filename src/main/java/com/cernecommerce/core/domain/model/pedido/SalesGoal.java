package com.cernecommerce.core.domain.model.pedido;

import com.cernecommerce.core.domain.exception.pedido.InvalidSalesGoalAmountException;
import com.cernecommerce.core.domain.exception.pedido.InvalidSalesGoalStretchException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.YearMonth;

/**
 * Meta mensal de faturamento (pendência 9). Uma por mês, valendo para todos os canais.
 *
 * @param stretchAmount "unicórnio": meta ousada, opcional; quando há, fica acima de {@code amount}
 */
public record SalesGoal(YearMonth month, BigDecimal amount, BigDecimal stretchAmount, String updatedBy,
        Instant updatedAt) {

    public SalesGoal {
        if (month == null) {
            throw new IllegalArgumentException("month é obrigatório");
        }
        if (amount == null || amount.signum() <= 0 || casasDemais(amount)) {
            throw new InvalidSalesGoalAmountException();
        }
        amount = amount.setScale(2, RoundingMode.UNNECESSARY);
        if (stretchAmount != null) {
            if (casasDemais(stretchAmount) || stretchAmount.compareTo(amount) <= 0) {
                throw new InvalidSalesGoalStretchException();
            }
            stretchAmount = stretchAmount.setScale(2, RoundingMode.UNNECESSARY);
        }
    }

    /** Sem unicórnio. */
    public SalesGoal(YearMonth month, BigDecimal amount, String updatedBy, Instant updatedAt) {
        this(month, amount, null, updatedBy, updatedAt);
    }

    private static boolean casasDemais(BigDecimal v) {
        return v.scale() > 2 && v.stripTrailingZeros().scale() > 2;
    }
}
