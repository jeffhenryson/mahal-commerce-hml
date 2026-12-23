package com.cernecommerce.core.domain.model.assistente;

import java.math.BigDecimal;
import java.time.YearMonth;

/**
 * Gasto de um usuário num mês ({@code GET /assistente/uso/meu}).
 *
 * @param custoEstimado nulo sem preço para algum modelo usado ou quando quem pede não pode ver custo
 */
public record UsoProprio(YearMonth mes, long respostas, UsoTokens uso, BigDecimal custoEstimado,
        String moeda) { }
