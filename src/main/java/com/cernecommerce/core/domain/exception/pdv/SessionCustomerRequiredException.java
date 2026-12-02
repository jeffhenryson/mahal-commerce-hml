package com.cernecommerce.core.domain.exception.pdv;

/**
 * PDV-F064 — a sessão com a essência do cliente exige a mesa vinculada a um cliente: o pacote é dele.
 * 400 SESSION_CUSTOMER_REQUIRED.
 */
public class SessionCustomerRequiredException extends RuntimeException {

    public SessionCustomerRequiredException(Long comandaId) {
        super("Vincule o cliente à mesa #" + comandaId + " para usar a essência que ele comprou");
    }
}
