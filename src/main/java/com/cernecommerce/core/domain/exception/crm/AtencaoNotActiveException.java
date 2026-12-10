package com.cernecommerce.core.domain.exception.crm;

/** Remover a marcação de um cliente que não está marcado. */
public class AtencaoNotActiveException extends RuntimeException {
    public AtencaoNotActiveException(Long customerId) {
        super("O cliente " + customerId + " não está marcado");
    }
}
