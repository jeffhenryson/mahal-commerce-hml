package com.cernecommerce.core.domain.model.crm;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;

/**
 * Um fato registrado sobre um cliente "de olho". Fica mesmo depois de a marcação ser removida.
 *
 * @param ocorridoEm hora local da loja, como o operador digitou
 */
public record ClienteOcorrencia(Long id, Long customerId, Long atencaoId, LocalDateTime ocorridoEm, String descricao,
        String produtos, BigDecimal valorEstimado, Long orderId, String registradoPor, Instant registradoEm) {

    /** A descrição é sensível: fora do {@code toString} para não vazar num log. */
    @Override
    public String toString() {
        return "ClienteOcorrencia[id=" + id + ", customerId=" + customerId + "]";
    }
}
