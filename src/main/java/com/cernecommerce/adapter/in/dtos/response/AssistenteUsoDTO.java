package com.cernecommerce.adapter.in.dtos.response;

import java.math.BigDecimal;
import java.util.List;

/**
 * Uso do assistente no mês ({@code GET /assistente/uso}). {@code tokensNoLimite} = entrada + escrita no cache +
 * saída (a leitura do cache não conta). {@code custoEstimado} nulo quando falta o preço de algum modelo usado.
 * Desde a V246 vem do registro de uso, que não se apaga com as conversas.
 */
public record AssistenteUsoDTO(String mes, Long limiteMensal, long tokensNoLimite, long tokensEntrada,
        long tokensSaida, long tokensCache, long tokensCacheEscrita, BigDecimal custoEstimado, String moeda,
        List<Usuario> usuarios) {

    public record Usuario(String username, long respostas, long tokensEntrada, long tokensSaida, long tokensCache,
            long tokensCacheEscrita, BigDecimal custoEstimado) { }
}
