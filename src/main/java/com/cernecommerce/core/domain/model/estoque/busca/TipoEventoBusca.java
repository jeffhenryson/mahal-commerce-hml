package com.cernecommerce.core.domain.model.estoque.busca;

/** O que aconteceu na busca registrada (PROMPT_BACKEND_BUSCA_PRODUTOS §6.1). */
public enum TipoEventoBusca {
    /** A busca não achou nada. */
    SEM_RESULTADO,
    /** A busca exata não achou e o usuário clicou num resultado aproximado. */
    APROXIMADA_CLICADA
}
