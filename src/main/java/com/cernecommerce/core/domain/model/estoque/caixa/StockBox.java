package com.cernecommerce.core.domain.model.estoque.caixa;

import com.cernecommerce.core.domain.exception.estoque.BoxNotClosedException;

import java.time.Instant;

/**
 * Uma caixa de um SKU num depósito ({@code stock_box}, V224; PROMPT_BACKEND_CAIXAS_CONTAGEM §1). É uma subdivisão
 * <b>aditiva</b> do saldo, como o lote (EST-F008): {@code stock_balance.quantity} continua sendo o total, e as
 * soltas são o que sobra ({@link ConsumoCaixas#soltas}). Imutável; cada transição devolve uma cópia.
 *
 * @param code            {@code CX-0142}, do id ({@link #codigo}); nulo só antes de gravar
 * @param entryMovementId a ENTRADA que criou a caixa
 * @param stockCountId    a contagem que criou a caixa (sobra na aprovação, fatia C)
 * @param openOrderId     o pedido que abriu a caixa (motivo {@code VENDA})
 * @param openMovementId  a SAIDA que abriu a caixa; é por ela que o pedido do PDV, numerado depois da baixa, chega
 *                        à caixa
 * @param closeReason     por que esvaziou sem venda ({@link #CONTROLE_DESLIGADO})
 */
public record StockBox(Long id, String sku, Long warehouseId, String code, int initialUnits, int remainingUnits,
        StockBoxStatus status, Long entryMovementId, Long goodsReceiptId, Long stockCountId, Instant receivedAt,
        Instant openedAt, String openedBy, BoxOpenReason openReason, Long openOrderId, Long openMovementId,
        Instant emptiedAt, Instant lostAt, Long lostCountId, String closeReason, Long version) {

    /** Motivo gravado em {@code close_reason} quando o interruptor é desligado com caixas ativas. */
    public static final String CONTROLE_DESLIGADO = "CONTROLE_DESLIGADO";

    public StockBox {
        if (sku == null || sku.isBlank()) {
            throw new IllegalArgumentException("sku da caixa é obrigatório");
        }
        if (warehouseId == null) {
            throw new IllegalArgumentException("depósito da caixa é obrigatório");
        }
        if (status == null) {
            throw new IllegalArgumentException("status da caixa é obrigatório");
        }
        if (initialUnits < 1) {
            throw new IllegalArgumentException("a caixa precisa ter pelo menos 1 unidade");
        }
        if (remainingUnits < 0 || remainingUnits > initialUnits) {
            throw new IllegalArgumentException("unidades restantes fora de 0.." + initialUnits);
        }
        if (status == StockBoxStatus.FECHADA && remainingUnits != initialUnits) {
            throw new IllegalArgumentException("caixa fechada tem todas as unidades");
        }
        if (status == StockBoxStatus.VAZIA && remainingUnits != 0) {
            throw new IllegalArgumentException("caixa vazia não tem unidades");
        }
    }

    /** Caixa nova, fechada, de uma ENTRADA. */
    public static StockBox fechada(String sku, Long warehouseId, int units, Long entryMovementId, Long goodsReceiptId,
            Instant receivedAt) {
        return new StockBox(null, sku, warehouseId, null, units, units, StockBoxStatus.FECHADA, entryMovementId,
                goodsReceiptId, null, receivedAt, null, null, null, null, null, null, null, null, null, null);
    }

    /** Caixa fechada a mais achada numa contagem aprovada (V224 {@code stock_count_id}). */
    public static StockBox daContagem(String sku, Long warehouseId, int units, Long stockCountId, Instant at) {
        return new StockBox(null, sku, warehouseId, null, units, units, StockBoxStatus.FECHADA, null, null,
                stockCountId, at, null, null, null, null, null, null, null, null, null, null);
    }

    /** {@code CX-} e o id com pelo menos 4 dígitos: único e nunca reutilizado, porque o id não volta. */
    public static String codigo(long id) {
        return String.format("CX-%04d", id);
    }

    /** Fechada ou aberta: ainda tem unidades que contam no saldo. */
    public boolean ativa() {
        return status == StockBoxStatus.FECHADA || status == StockBoxStatus.ABERTA;
    }

    public StockBox withId(Long newId) {
        return new StockBox(newId, sku, warehouseId, code, initialUnits, remainingUnits, status, entryMovementId,
                goodsReceiptId, stockCountId, receivedAt, openedAt, openedBy, openReason, openOrderId, openMovementId,
                emptiedAt, lostAt, lostCountId, closeReason, version);
    }

    public StockBox withCode(String newCode) {
        return new StockBox(id, sku, warehouseId, newCode, initialUnits, remainingUnits, status, entryMovementId,
                goodsReceiptId, stockCountId, receivedAt, openedAt, openedBy, openReason, openOrderId, openMovementId,
                emptiedAt, lostAt, lostCountId, closeReason, version);
    }

    /** Abre a caixa fechada; o saldo não muda (as unidades passam de "fechadas" para "abertas"). */
    public StockBox abrir(BoxOpenReason reason, String by, Long orderId, Long movementId, Instant at) {
        if (status != StockBoxStatus.FECHADA) {
            throw new BoxNotClosedException(code == null ? String.valueOf(id) : code, status);
        }
        return new StockBox(id, sku, warehouseId, code, initialUnits, remainingUnits, StockBoxStatus.ABERTA,
                entryMovementId, goodsReceiptId, stockCountId, receivedAt, at, by, reason, orderId, movementId,
                emptiedAt, lostAt, lostCountId, closeReason, version);
    }

    /** Tira {@code units} da caixa aberta; a que chega a zero fica {@code VAZIA}. */
    public StockBox consumir(int units, Instant at) {
        if (status != StockBoxStatus.ABERTA) {
            throw new IllegalStateException("só se consome caixa aberta (" + code + " está " + status + ")");
        }
        if (units < 1 || units > remainingUnits) {
            throw new IllegalArgumentException("consumo de " + units + " fora de 1.." + remainingUnits);
        }
        int left = remainingUnits - units;
        return new StockBox(id, sku, warehouseId, code, initialUnits, left,
                left == 0 ? StockBoxStatus.VAZIA : StockBoxStatus.ABERTA, entryMovementId, goodsReceiptId,
                stockCountId, receivedAt, openedAt, openedBy, openReason, openOrderId, openMovementId,
                left == 0 ? at : emptiedAt, lostAt, lostCountId, closeReason, version);
    }

    /** Interruptor desligado: a caixa ativa vira {@code VAZIA} e as unidades passam a ser soltas. */
    public StockBox desligarControle(Instant at) {
        if (!ativa()) {
            return this;
        }
        return new StockBox(id, sku, warehouseId, code, initialUnits, 0, StockBoxStatus.VAZIA, entryMovementId,
                goodsReceiptId, stockCountId, receivedAt, openedAt, openedBy, openReason, openOrderId, openMovementId,
                at, lostAt, lostCountId, CONTROLE_DESLIGADO, version);
    }

    /**
     * Fechada que a contagem aprovada não achou: {@code PERDIDA}, com a contagem em {@code lost_count_id}. As
     * unidades deixam de contar como caixa e passam a soltas; o ajuste da aprovação as tira do saldo.
     */
    public StockBox perder(Long countId, Instant at) {
        if (status != StockBoxStatus.FECHADA) {
            throw new BoxNotClosedException(code == null ? String.valueOf(id) : code, status);
        }
        return new StockBox(id, sku, warehouseId, code, initialUnits, remainingUnits, StockBoxStatus.PERDIDA,
                entryMovementId, goodsReceiptId, stockCountId, receivedAt, openedAt, openedBy, openReason, openOrderId,
                openMovementId, emptiedAt, at, countId, closeReason, version);
    }

    /** O pedido do PDV, que só tem id depois da baixa. */
    public StockBox comPedido(Long orderId) {
        return new StockBox(id, sku, warehouseId, code, initialUnits, remainingUnits, status, entryMovementId,
                goodsReceiptId, stockCountId, receivedAt, openedAt, openedBy, openReason, orderId, openMovementId,
                emptiedAt, lostAt, lostCountId, closeReason, version);
    }
}
