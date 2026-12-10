package com.cernecommerce.core.domain.exception.estoque;

/** Produtos em teste: campo ausente ou inválido (400 {@code INVALID_PRODUTO_TESTE}, com o nome do campo). */
public class InvalidProdutoTesteException extends RuntimeException {

    private final String campo;

    public InvalidProdutoTesteException(String campo, String detalhe) {
        super("Campo inválido '" + campo + "': " + detalhe);
        this.campo = campo;
    }

    public String campo() {
        return campo;
    }
}
