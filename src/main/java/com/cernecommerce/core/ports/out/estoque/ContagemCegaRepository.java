package com.cernecommerce.core.ports.out.estoque;

import com.cernecommerce.core.domain.model.estoque.contagem.ContagemCega;
import com.cernecommerce.core.domain.model.estoque.contagem.EscopoContagem;
import com.cernecommerce.core.domain.model.estoque.contagem.ItemContagem;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Contagem cega (PROMPT_BACKEND_CAIXAS_CONTAGEM §2, V225–V227): as colunas novas de {@code stock_count} e
 * {@code stock_count_item} e a foto {@code stock_count_snapshot}. O cabeçalho nasce pelo
 * {@link StockCountRepository#save} de sempre; daqui sai o resto.
 */
public interface ContagemCegaRepository {

    /**
     * SKUs contáveis do depósito no escopo: produtos ativos, sem kit, sem lote, sem base só-estrutura; cada variação
     * ativa é um SKU. Com o saldo, o custo (médio, senão o do cadastro) e o preço de agora (para a foto). Sem o filtro {@code onlyLastDiff}.
     */
    List<SkuContavel> contaveis(Long warehouseId, EscopoContagem escopo);

    /** SKUs com diferença na última contagem fechada (APROVADA/PARCIAL) do depósito. */
    Set<String> comDiferencaNaUltima(Long warehouseId);

    /**
     * Contagem ABERTA/EM_REVISAO do depósito que já cobre algum destes SKUs (pela foto, que tem uma linha por nível
     * de cigarro); balanço antigo aberto cobre tudo.
     */
    Optional<Sobreposicao> sobreposicao(Long warehouseId, Collection<String> skus);

    void marcarCega(Long countId, EscopoContagem escopo, boolean split, Instant snapshotAt);

    void gravarFoto(Long countId, List<LinhaFoto> linhas);

    void criarItens(Long countId, List<ItemContagem> itens);

    Optional<ContagemCega> buscar(Long id);

    Map<Long, ContagemCega> buscar(Collection<Long> ids);

    /** Grava status, pausa, envio e atribuições; {@code agora} fecha {@code closed_at} quando cancela. */
    void salvar(ContagemCega contagem, Instant agora);

    List<ItemContagem> itens(Long countId);

    Optional<ItemContagem> item(Long countId, String sku);

    void salvarItem(Long countId, ItemContagem item);

    Map<String, ProdutoDoItem> produtos(Collection<String> skus);

    /** O SKU da contagem com este código de barras (do produto ou da variação) ou com este SKU. */
    Optional<String> skuPorCodigo(Long countId, String codigo);

    Map<Long, String> nomesDasCategorias(Collection<Long> ids);

    // ── Fatia C: revisão e aprovação ──────────────────────────────────────────────────────────

    /** {@code SELECT ... FOR UPDATE} no cabeçalho: duas aprovações ao mesmo tempo não lançam o ajuste em dobro. */
    void travar(Long countId);

    /** O SKU do catálogo com este código de barras (produto ou variação), para achar o nível de cigarro bipado. */
    Optional<String> skuDoCatalogo(String codigo);

    /** Quantidade, custo e preço de cada SKU na foto (V226). */
    Map<String, PrecoDaFoto> foto(Long countId);

    /** Saídas por venda (pedido, comanda, reserva) destes SKUs no depósito depois de {@code desde}. */
    List<SaidaDeVenda> vendasDesde(Long warehouseId, Collection<String> skus, Instant desde);

    /** Movimentações, aberturas e perdas de caixa destes SKUs no depósito desde {@code desde}, mais recentes antes. */
    List<LinhaMovimento> movimentos(Long warehouseId, Collection<String> skus, Instant desde);

    /**
     * {@code expected_quantity}/{@code difference} do item, as colunas do balanço antigo: o {@code GET} do gerente e
     * o "só a última diferença" passam a enxergar a decisão.
     */
    void gravarDiferenca(Long countId, String sku, BigDecimal esperado, BigDecimal diferenca);

    // ── Fatia D: dashboard e última contagem por categoria ────────────────────────────────────

    /** Contagens cegas {@code EM_REVISAO}, da mais antiga para a mais nova. */
    List<ContagemCega> emRevisao();

    /** Categorias com algum produto contável; uma linha de id nulo quando há produto sem categoria. */
    List<CategoriaContavel> categoriasContaveis();

    /**
     * Última contagem encerrada em que algum item de cada categoria foi contado e não ignorado. Balanço antigo não
     * gravava categoria nem aprovação: vale a categoria atual do produto e o {@code closed_at}.
     *
     * @param warehouseId nulo = todos os depósitos
     */
    List<UltimaDaCategoria> ultimaPorCategoria(Long warehouseId);

    record CategoriaContavel(Long id, String name) {
    }

    record UltimaDaCategoria(Long categoryId, Instant at) {
    }

    record PrecoDaFoto(BigDecimal quantity, BigDecimal unitCost, BigDecimal salePrice) {
    }

    record SaidaDeVenda(String sku, Instant at, BigDecimal quantity) {
    }

    record LinhaMovimento(String id, String sku, String type, BigDecimal quantity, String reason, String username,
            Instant createdAt, String orderNumber, String boxCode) {
    }

    /**
     * @param caixas   SKU controlado por caixas (V223)
     * @param sortKey  categoria → marca → nome, para a fila
     */
    record SkuContavel(String sku, boolean caixas, Long categoryId, Long brandId, String sortKey, BigDecimal quantity,
            BigDecimal unitCost, BigDecimal salePrice) {
    }

    /** Uma linha de {@code stock_count_snapshot} (V226). */
    record LinhaFoto(String sku, BigDecimal quantity, Integer closedBoxes, Integer closedUnits, Integer openUnits,
            BigDecimal looseUnits, BigDecimal unitCost, BigDecimal salePrice, Long categoryId, Long brandId,
            String sortKey) {
    }

    record Sobreposicao(Long countId, Integer displayNumber) {
    }

    record ProdutoDoItem(String sku, String productName, String variantLabel, String brand, String category,
            String barcode, String imageUrl) {
    }
}
