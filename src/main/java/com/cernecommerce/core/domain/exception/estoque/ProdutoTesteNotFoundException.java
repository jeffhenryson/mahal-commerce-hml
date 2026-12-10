package com.cernecommerce.core.domain.exception.estoque;

/** Produto sem teste aberto (404 {@code PRODUTO_TESTE_NOT_FOUND}). */
public class ProdutoTesteNotFoundException extends RuntimeException {

    public ProdutoTesteNotFoundException(String sku) {
        super("O produto " + sku + " não tem teste aberto");
    }
}
