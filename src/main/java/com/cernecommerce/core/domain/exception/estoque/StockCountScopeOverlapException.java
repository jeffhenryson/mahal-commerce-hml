package com.cernecommerce.core.domain.exception.estoque;

/**
 * Já existe contagem aberta ou em revisão no depósito com SKU em comum (409 {@code STOCK_COUNT_SCOPE_OVERLAP}, com
 * {@code countId} e {@code displayNumber}). Substitui {@link StockCountAlreadyOpenException} na contagem cega.
 */
public class StockCountScopeOverlapException extends RuntimeException {

    private final Long countId;
    private final Integer displayNumber;

    public StockCountScopeOverlapException(Long countId, Integer displayNumber) {
        super("A contagem #" + (displayNumber != null ? displayNumber : countId)
                + " já cobre parte destes produtos");
        this.countId = countId;
        this.displayNumber = displayNumber;
    }

    public Long getCountId() {
        return countId;
    }

    public Integer getDisplayNumber() {
        return displayNumber;
    }
}
