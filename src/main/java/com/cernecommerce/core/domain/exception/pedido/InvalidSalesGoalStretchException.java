package com.cernecommerce.core.domain.exception.pedido;

/** Unicórnio (meta ousada) que não fica acima da meta, ou com mais de 2 casas decimais. */
public class InvalidSalesGoalStretchException extends RuntimeException {
    public InvalidSalesGoalStretchException() {
        super("O unicórnio precisa ser maior que a meta, com no máximo 2 casas decimais");
    }
}
