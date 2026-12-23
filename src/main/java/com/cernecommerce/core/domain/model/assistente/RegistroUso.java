package com.cernecommerce.core.domain.model.assistente;

/**
 * Gasto de um turno do assistente, gravado no fim de todo turno (também com erro ou cancelado). Não se apaga com a
 * conversa: é a base do limite mensal e dos relatórios.
 *
 * @param mensagemId a resposta gravada; nula quando o turno terminou sem resposta
 * @param provedor   quem respondeu; nulo quando o turno falhou antes de saber
 */
public record RegistroUso(String conversaId, String mensagemId, String username, String provedor, String modelo,
        UsoTokens uso) { }
