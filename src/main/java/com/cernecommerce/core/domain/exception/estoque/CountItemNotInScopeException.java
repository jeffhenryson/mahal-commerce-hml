package com.cernecommerce.core.domain.exception.estoque;

/** SKU ou código de barras que não é item desta contagem (404 {@code NOT_IN_SCOPE}). */
public class CountItemNotInScopeException extends RuntimeException {
    public CountItemNotInScopeException(Long countId, String skuOuCodigo) {
        super(skuOuCodigo + " não faz parte da contagem " + countId);
    }
}
