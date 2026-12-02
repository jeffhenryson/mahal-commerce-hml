package com.cernecommerce.core.domain.exception.pdv;

/**
 * PDV-F064 — o item de pedido informado não é um pacote de essência deste cliente que ainda vale: de
 * outro cliente, de pedido não concluído, totalmente reembolsado, que não é essência de sessão (ou não
 * tem faixa), ou com sabor diferente do da sessão. 400 CUSTOMER_PACKAGE_INVALID.
 */
public class CustomerPackageInvalidException extends RuntimeException {

    public CustomerPackageInvalidException(String message) {
        super(message);
    }
}
