package com.cernecommerce.core.domain.exception.estoque;

/**
 * EST-F055 — o SKU é de um item de uso interno do salão ({@code ProductType.USO_SALAO}): tem
 * estoque, mas não é vendido em canal nenhum (PDV, mesa, marketplace, troca, kit). 422
 * {@code PRODUCT_NOT_FOR_SALE}.
 */
public class ProductNotForSaleException extends RuntimeException {

    private final String sku;

    public ProductNotForSaleException(String sku) {
        super("Item de uso do salão não é vendido: " + sku);
        this.sku = sku;
    }

    public String getSku() {
        return sku;
    }
}
