package com.cernecommerce.core.domain.exception.estoque;

/**
 * AJUSTE absoluto num SKU controlado por caixas (422 {@code BOX_CONTROLLED_ABSOLUTE_ADJUST}): o ajuste não sabe
 * quais caixas mexer. A correção passa pela contagem ou por entrada/saída.
 */
public class BoxControlledAbsoluteAdjustException extends RuntimeException {

    public BoxControlledAbsoluteAdjustException(String sku) {
        super("O SKU " + sku + " é controlado por caixas: corrija pela contagem ou por entrada/saída, não por ajuste");
    }
}
