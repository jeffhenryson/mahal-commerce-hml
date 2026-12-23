package com.cernecommerce.adapter.in.dtos.response;

import com.cernecommerce.core.domain.model.assistente.UsoConversa;
import com.cernecommerce.core.domain.model.assistente.UsoProprio;
import com.cernecommerce.core.domain.model.assistente.UsoTokens;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;

/**
 * Tokens gastos (V246): de uma resposta, de um turno, de uma conversa ou do mês do usuário.
 * <ul>
 *   <li>{@code tokensNoLimite}: o que conta no limite mensal da loja (entrada + escrita no cache + saída);</li>
 *   <li>{@code tokensCache}: entrada lida do cache, que custa uma fração e não conta no limite;</li>
 *   <li>{@code respostas}: só no total da conversa e do mês (turnos, contando os regerados e os que falharam);</li>
 *   <li>{@code custoEstimado}/{@code moeda}: só para quem tem INTEGRATION_MANAGE e com preço configurado.</li>
 * </ul>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record AssistenteTokensDTO(Long respostas, long tokensEntrada, long tokensSaida, long tokensCache,
        long tokensCacheEscrita, long tokensNoLimite, BigDecimal custoEstimado, String moeda) {

    public static AssistenteTokensDTO de(UsoTokens u) {
        return new AssistenteTokensDTO(null, u.entrada(), u.saida(), u.cache(), u.cacheEscrita(), u.contaNoLimite(),
                null, null);
    }

    public static AssistenteTokensDTO de(UsoConversa c) {
        UsoTokens u = c.total();
        return new AssistenteTokensDTO(c.respostas(), u.entrada(), u.saida(), u.cache(), u.cacheEscrita(),
                u.contaNoLimite(), c.custoEstimado(), c.moeda());
    }

    public static AssistenteTokensDTO de(UsoProprio p) {
        UsoTokens u = p.uso();
        return new AssistenteTokensDTO(p.respostas(), u.entrada(), u.saida(), u.cache(), u.cacheEscrita(),
                u.contaNoLimite(), p.custoEstimado(), p.moeda());
    }
}
