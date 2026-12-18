package com.cernecommerce.core.domain.exception.crm;

/** O cliente já tem aniversário: a pergunta do PDV só completa, nunca troca. */
public class BirthdayAlreadySetException extends RuntimeException {

    public BirthdayAlreadySetException(Long customerId) {
        super("O cliente " + customerId + " já tem aniversário cadastrado.");
    }
}
