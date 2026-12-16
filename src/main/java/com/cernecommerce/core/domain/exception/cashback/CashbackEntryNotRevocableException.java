package com.cernecommerce.core.domain.exception.cashback;

/**
 * Só um ganho ({@code EARNED}) que ainda não foi revertido nem expirado pode ser revogado: revogar um
 * resgate, um estorno ou um ganho já anulado não tem sentido contábil.
 */
public class CashbackEntryNotRevocableException extends RuntimeException {
    public CashbackEntryNotRevocableException(Long entryId, String reason) {
        super("Lançamento de cashback " + entryId + " não pode ser revogado: " + reason);
    }

    private CashbackEntryNotRevocableException(String message) {
        super(message);
    }

    /** Fatia C das fichas: o pedido não tem ganho vivo desse cliente para revogar. */
    public static CashbackEntryNotRevocableException doPedido(Long orderId) {
        return new CashbackEntryNotRevocableException(
                "O pedido " + orderId + " não tem ganho de cashback ainda vivo para revogar");
    }
}
