package com.cernecommerce.core.domain.model.estoque.contagem;

/** Decisão do gerente sobre um item na revisão (§2.6). */
public enum DecisaoContagem {
    /** Lança o ajuste (delta contado − esperado no momento). */
    APROVADO,
    /** Mantém o estoque do sistema. */
    IGNORADO,
    /** Zera o contado e devolve o item à fila; a contagem volta a ABERTA. */
    RECONTAGEM
}
