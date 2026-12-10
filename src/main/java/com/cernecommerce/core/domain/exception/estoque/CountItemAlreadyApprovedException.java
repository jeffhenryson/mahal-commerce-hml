package com.cernecommerce.core.domain.exception.estoque;

/**
 * O item já foi aprovado e o ajuste já foi lançado (409 {@code COUNT_ITEM_ALREADY_APPROVED}): mudar a decisão
 * desfaria o estoque pela metade.
 */
public class CountItemAlreadyApprovedException extends RuntimeException {

    private final String sku;

    public CountItemAlreadyApprovedException(Long countId, String sku) {
        super("O item " + sku + " da contagem " + countId + " já foi aprovado e ajustado");
        this.sku = sku;
    }

    public String getSku() {
        return sku;
    }
}
