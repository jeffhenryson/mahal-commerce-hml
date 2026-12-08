package com.cernecommerce.core.domain.exception.estoque;

/**
 * EST-F055 — o produto (ou uma variação dele) é componente de alguma receita de kit e por isso
 * não pode virar item do salão: o kit passaria a baixar um SKU que não é vendido. 409
 * {@code PRODUCT_IS_KIT_COMPONENT}.
 */
public class ProductIsKitComponentException extends RuntimeException {
    public ProductIsKitComponentException(String sku) {
        super("Produto é componente de um kit e não pode virar item do salão: " + sku);
    }
}
