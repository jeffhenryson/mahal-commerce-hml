package com.cernecommerce.core.domain.model.estoque.contagem;

/** Resposta do {@code PUT} de um item: aceito, ou "conte de novo" (sem dizer se está acima ou abaixo). */
public enum ResultadoContagem {
    ACCEPTED,
    RECOUNT_REQUESTED
}
