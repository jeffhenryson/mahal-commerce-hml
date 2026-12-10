package com.cernecommerce.core.domain.exception.estoque;

/**
 * Operação do balanço antigo numa contagem cega (409): {@code /close} → {@code USE_APPROVE} (a cega fecha pela
 * aprovação); {@code POST /items} → {@code USE_PUT} (a cega conta pelo {@code PUT /items/{sku}}).
 */
public class BlindStockCountException extends RuntimeException {

    private final String code;

    public BlindStockCountException(Long countId, String code) {
        super("A contagem " + countId + " é cega: " + ("USE_APPROVE".equals(code)
                ? "feche pela aprovação" : "conte pelo PUT /items/{sku}"));
        this.code = code;
    }

    public String code() {
        return code;
    }
}
