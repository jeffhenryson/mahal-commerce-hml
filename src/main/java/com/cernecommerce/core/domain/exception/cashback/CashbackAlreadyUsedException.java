package com.cernecommerce.core.domain.exception.cashback;

/**
 * PDV UX parte 4 — trocar o cliente de um pedido estorna o cashback que ele gerou para o cliente
 * anterior. Se o anterior já resgatou parte desse ganho, não há o que estornar sem deixar o saldo
 * negativo: nada muda e vira 409 {@code CASHBACK_ALREADY_USED}.
 */
public class CashbackAlreadyUsedException extends RuntimeException {

    public CashbackAlreadyUsedException(Long orderId, Long customerId) {
        super("O cliente " + customerId + " já usou o cashback do pedido " + orderId
                + ": o pedido não pode passar para outro cliente.");
    }
}
