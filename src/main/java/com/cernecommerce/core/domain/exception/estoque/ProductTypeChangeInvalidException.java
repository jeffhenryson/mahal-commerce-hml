package com.cernecommerce.core.domain.exception.estoque;

import com.cernecommerce.core.domain.model.estoque.ProductType;

/**
 * EST-F055 — troca de tipo que o PATCH do produto não faz. Só {@code SIMPLES ↔ USO_SALAO} muda
 * por ali; {@code KIT} entra e sai pela receita, e item do salão não vira kit. 422
 * {@code PRODUCT_TYPE_CHANGE_INVALID}.
 */
public class ProductTypeChangeInvalidException extends RuntimeException {
    public ProductTypeChangeInvalidException(String sku, ProductType from, ProductType to) {
        super("Tipo do produto " + sku + " não pode mudar de " + from + " para " + to
                + ": só SIMPLES ↔ USO_SALAO muda pelo cadastro; KIT é pela receita");
    }
}
