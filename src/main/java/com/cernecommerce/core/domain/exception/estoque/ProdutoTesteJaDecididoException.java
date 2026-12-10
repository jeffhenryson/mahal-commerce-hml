package com.cernecommerce.core.domain.exception.estoque;

/** O teste já foi decidido e não muda mais (409 {@code PRODUTO_TESTE_DECIDIDO}). */
public class ProdutoTesteJaDecididoException extends RuntimeException {

    public ProdutoTesteJaDecididoException(String sku) {
        super("O teste do produto " + sku + " já foi decidido");
    }
}
