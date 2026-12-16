package com.cernecommerce.core.ports.out.estoque;

import com.cernecommerce.core.domain.model.estoque.caixa.BoxComposition;
import com.cernecommerce.core.domain.model.estoque.caixa.StockBox;
import com.cernecommerce.core.domain.model.estoque.caixa.StockBoxStatus;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Caixas ({@code stock_box}, V224) e o interruptor "Controlar por caixas" ({@code box_controlled}, V223). */
public interface StockBoxRepository {

    /** Grava; na inserção devolve com id e código ({@link StockBox#codigo}). */
    StockBox save(StockBox box);

    List<StockBox> saveAll(List<StockBox> boxes);

    Optional<StockBox> findById(Long id);

    /** Fechadas e abertas do SKU no depósito. */
    List<StockBox> findActive(String sku, Long warehouseId);

    /** {@code warehouseId} nulo = todos os depósitos; {@code statuses} vazio = todos os status. */
    List<StockBox> find(String sku, Long warehouseId, Set<StockBoxStatus> statuses);

    /** Fechadas e abertas dos SKUs; {@code warehouseId} nulo = todos os depósitos. */
    List<StockBox> findActiveBySkus(Collection<String> skus, Long warehouseId);

    /** Abertas; {@code warehouseId} nulo = todos os depósitos. */
    List<StockBox> findOpen(Long warehouseId);

    /** Caixas abertas pela venda do pedido. */
    List<StockBox> findOpenedByOrder(Long orderId);

    /** Caixas criadas pelas entradas do recebimento. */
    List<StockBox> findByGoodsReceipt(Long goodsReceiptId);

    /** O pedido do PDV, numerado depois da baixa: carimba as caixas abertas por estas SAIDAs. */
    void assignOrder(Collection<Long> openMovementIds, Long orderId);

    /** V238 — grava de que caixa saiu cada unidade da SAIDA. */
    void registrarSaidas(Long movementId,
            List<com.cernecommerce.core.domain.model.estoque.caixa.ConsumoCaixas.Saida> saidas);

    /** V238 — por movimentação, na ordem do consumo. Sem registro (anterior à V238 ou sem caixas) fica fora do mapa. */
    Map<Long, List<com.cernecommerce.core.domain.model.estoque.caixa.OrigemCaixa>> origensPorMovimento(
            Collection<Long> movementIds);

    /** A composição da última entrada com caixas do SKU (caixas e o resto da entrada como soltas). */
    Optional<BoxComposition> lastComposition(String sku);

    /** Última SAIDA de venda (pedido, comanda, reserva) de cada SKU; {@code warehouseId} nulo = todos. */
    Map<String, Instant> lastSaleAt(Collection<String> skus, Long warehouseId);

    /** Saldo físico ({@code stock_balance.quantity}) por SKU; {@code warehouseId} nulo = soma dos depósitos. */
    Map<String, java.math.BigDecimal> balances(Collection<String> skus, Long warehouseId);

    boolean isBoxControlled(String sku);

    /** Dos SKUs (base ou variação), os controlados por caixas. */
    Set<String> boxControlledAmong(Collection<String> skus);

    /** Grava o interruptor no produto (SKU da base) ou na variação. */
    void setBoxControlled(String sku, boolean enabled);
}
