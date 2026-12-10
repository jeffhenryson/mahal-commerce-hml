package com.cernecommerce.core.domain.model.estoque.caixa;

/** Por que o SKU não pode ser controlado por caixas (422 {@code BOX_CONTROL_NOT_ALLOWED}). */
public enum BoxControlBlock {
    /** Cigarro tem carteira/maço/solto ({@code SkuPackaging}, EST-F032) ou é da categoria cigarro. */
    CIGARRO,
    /** Kit. */
    KIT,
    /** Base de um produto com variações que não se vende ({@code parentSellable} desligado). */
    SO_ESTRUTURA,
    /** Produto de sessão: a lata aberta ({@code OpenPackage}) já é o controle dele. */
    SESSAO,
    /** Lote com validade ({@code lotTracked}): a subdivisão do saldo já é o lote. */
    LOTE
}
