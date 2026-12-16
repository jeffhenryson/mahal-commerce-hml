package com.cernecommerce.core.domain.model.cashback;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Retrato do saldo de cashback de um cliente num instante (CRM-F003).
 *
 * @param available soma das entradas já liberadas ({@code available_at <= now()}) — o que o
 *        cliente pode efetivamente resgatar hoje.
 * @param pending soma dos ganhos {@link CashbackEntryType#EARNED} ainda em carência
 *        ({@code available_at > now()}).
 * @param expiringSoon soma dos ganhos disponíveis que vencem numa janela próxima — ver o
 *        parâmetro de consulta do endpoint que produz este valor.
 * @param nextExpiryAt fatia C das fichas — o vencimento mais próximo entre os ganhos liberados que ainda têm
 *        sobra (não resgatada nem anulada); {@code null} se não houver.
 * @param nextExpiryAmount a sobra que vence no mesmo dia da loja que {@code nextExpiryAt}, a mesma regra do
 *        {@code cashbackExpiraValor} da lista de clientes; {@code null} se não houver.
 */
public record CashbackBalance(BigDecimal available, BigDecimal pending, BigDecimal expiringSoon,
        Instant nextExpiryAt, BigDecimal nextExpiryAmount) {

    /** Saldo sem o próximo vencimento. */
    public CashbackBalance(BigDecimal available, BigDecimal pending, BigDecimal expiringSoon) {
        this(available, pending, expiringSoon, null, null);
    }

    public CashbackBalance {
        available = available == null ? BigDecimal.ZERO : available;
        pending = pending == null ? BigDecimal.ZERO : pending;
        expiringSoon = expiringSoon == null ? BigDecimal.ZERO : expiringSoon;
    }
}
