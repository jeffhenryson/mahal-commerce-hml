package com.cernecommerce.core.domain.model.pdv;

/**
 * O que o operador fez no turno além de vender (PDV-F047). {@link #OUTRO} e {@link #FECHAMENTO_CAIXA}
 * exigem observação: sem ela a linha não diz nada.
 */
public enum CashSessionActivityType {
    VARRER_LOJA,
    PASSAR_PANO,
    TROCAR_DINHEIRO,
    REPOSICAO,
    LIMPEZA_BANHEIRO,
    OUTRO,
    /**
     * PDV UX parte 4 — a decisão sobre a venda em andamento ao fechar o caixa ("mantida para o próximo
     * caixa" / "descartada"). O PDV grava depois que o caixa fecha, por isso é o único tipo aceito em
     * sessão fechada; e é um por sessão.
     */
    FECHAMENTO_CAIXA;

    /** Tipos que exigem {@code note}. */
    public boolean requiresNote() {
        return this == OUTRO || this == FECHAMENTO_CAIXA;
    }
}
