package com.cernecommerce.core.domain.model.assistente;

/**
 * Tokens de um turno, somados nas iterações. {@code entrada} é a entrada sem cache, {@code cache} a lida do cache,
 * {@code cacheEscrita} a escrita no cache (só o Claude informa; mais cara que a entrada) e {@code saida} inclui o
 * raciocínio.
 */
public record UsoTokens(long entrada, long saida, long cache, long cacheEscrita) {

    public static final UsoTokens ZERO = new UsoTokens(0, 0, 0, 0);

    /** Sem escrita no cache (OpenAI, Gemini e os registros anteriores à V246). */
    public UsoTokens(long entrada, long saida, long cache) {
        this(entrada, saida, cache, 0);
    }

    public UsoTokens mais(UsoTokens outro) {
        return new UsoTokens(entrada + outro.entrada, saida + outro.saida, cache + outro.cache,
                cacheEscrita + outro.cacheEscrita);
    }

    /** O que conta no limite mensal: a leitura do cache fica de fora (custa uma fração); a escrita entra. */
    public long contaNoLimite() {
        return entrada + cacheEscrita + saida;
    }

    public boolean vazio() {
        return entrada == 0 && saida == 0 && cache == 0 && cacheEscrita == 0;
    }
}
