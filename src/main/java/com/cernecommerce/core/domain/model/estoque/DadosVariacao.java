package com.cernecommerce.core.domain.model.estoque;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * O que a tabela de variações mostra além do cadastro (PROMPT_BACKEND_BUSCA_PRODUTOS §7, fatia F).
 *
 * @param createdAt   cadastro da variação (V237); estimado para as anteriores à migration
 * @param vendidos30d unidades vendidas nos últimos 30 dias; zero sem venda
 */
public record DadosVariacao(Instant createdAt, BigDecimal vendidos30d) {
}
