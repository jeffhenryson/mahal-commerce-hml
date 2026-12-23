package com.cernecommerce.core.domain.model.assistente;

import java.math.BigDecimal;
import java.util.Map;

/**
 * Gasto de uma conversa, com os turnos regerados e os que falharam (é gasto real).
 *
 * @param respostas     turnos registrados
 * @param custoEstimado nulo sem preço para algum modelo usado ou quando quem pede não pode ver custo
 * @param porMensagem   tokens por id de resposta gravada
 */
public record UsoConversa(long respostas, UsoTokens total, BigDecimal custoEstimado, String moeda,
        Map<String, UsoTokens> porMensagem) {

    public static final UsoConversa VAZIO = new UsoConversa(0, UsoTokens.ZERO, null, null, Map.of());
}
