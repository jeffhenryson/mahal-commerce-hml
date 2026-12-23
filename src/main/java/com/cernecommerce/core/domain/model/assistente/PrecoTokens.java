package com.cernecommerce.core.domain.model.assistente;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Preço por milhão de tokens de um provedor ou de um modelo, para o custo estimado. {@code cacheEscrita} nulo
 * cobra a escrita no cache pelo preço da entrada (subestima: no Claude ela custa 1,25x, ou 2x com TTL de 1 hora).
 */
public record PrecoTokens(BigDecimal entrada, BigDecimal saida, BigDecimal cache, BigDecimal cacheEscrita) {

    private static final BigDecimal MILHAO = BigDecimal.valueOf(1_000_000);

    public PrecoTokens(BigDecimal entrada, BigDecimal saida, BigDecimal cache) {
        this(entrada, saida, cache, null);
    }

    public BigDecimal custo(UsoTokens uso) {
        return BigDecimal.valueOf(uso.entrada()).multiply(entrada)
                .add(BigDecimal.valueOf(uso.saida()).multiply(saida))
                .add(BigDecimal.valueOf(uso.cache()).multiply(cache))
                .add(BigDecimal.valueOf(uso.cacheEscrita()).multiply(cacheEscrita == null ? entrada : cacheEscrita))
                .divide(MILHAO, 4, RoundingMode.HALF_UP);
    }
}
