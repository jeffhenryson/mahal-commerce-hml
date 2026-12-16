package com.cernecommerce.core.ports.out.estoque;

import com.cernecommerce.core.domain.model.estoque.ficha.CategoriaMovimento;
import com.cernecommerce.core.domain.model.estoque.ficha.VendasProduto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Consultas da ficha rápida do produto (fatia D do PROMPT_BACKEND_CRM_FICHAS). Pedido pago é a mesma regra do CRM;
 * o item reembolsado é descontado. Depósito nulo soma todos.
 */
public interface FichaProdutoQuery {

    /** Por SKU; SKU sem linha de saldo fica fora do mapa. */
    Map<String, Saldo> saldos(Collection<String> skus, Long warehouseId);

    /** Quantos kits de receita os componentes montam (a conta da lista do catálogo); zero sem receita. */
    BigDecimal montaveis(String kitSku, Long warehouseId);

    /** Mínimos configurados (maiores que zero); vazio sem nenhum. */
    Optional<Reposicao> reposicao(Collection<String> skus, Long warehouseId);

    /** Unidades vendidas desde {@code de}. */
    BigDecimal vendidas(Collection<String> skus, Instant de);

    /** Última venda de sempre; nula sem venda. */
    Instant ultimaVenda(Collection<String> skus);

    /** Última compra ou entrada manual: devolução, transferência, embalagem aberta e contagem não contam. */
    Instant ultimaEntrada(Collection<String> skus);

    /** Sessão ou adicional, pelo cadastro ou, se não existe mais, pelo que já foi vendido. */
    Optional<Sessao> sessao(String sku);

    /** Itens vendidos em {@code [de, ate)}, líquidos do reembolso; o todo reembolsado não vem. */
    List<VendasProduto.Linha> linhas(Collection<String> skus, Instant de, Instant ate);

    /**
     * Outros produtos dos pedidos que têm algum dos {@code skus} em {@code [de, ate)}, do mais frequente para o
     * menos. A variação conta no produto pai. {@code familia}: os SKUs do próprio produto, que ficam de fora.
     */
    List<Junto> compradoJunto(Collection<String> skus, Collection<String> familia, Instant de, Instant ate,
            int limite);

    /** A história inteira do cliente com o produto; vazio se o cliente não existe ou foi excluído. */
    Optional<VendasProduto.ClienteDoProduto> cliente(Collection<String> skus, Long customerId);

    long contarMovimentos(FiltroMovimentos filtro);

    /** Da mais nova para a mais antiga. */
    List<Movimento> movimentos(FiltroMovimentos filtro, long offset, int limite);

    /**
     * As que <b>podem</b> ser do pedido ou dos pedidos do cliente (um dos dois, o outro nulo), na mesma ordem. A
     * comanda entra inteira, mesmo com vários pedidos: {@link #pedidosDe} é quem decide.
     */
    List<Movimento> movimentosCandidatos(FiltroMovimentos filtro, Long orderId, Long customerId);

    /** Quantas vêm antes desta na lista. */
    long posicao(FiltroMovimentos filtro, Movimento movimento);

    /**
     * O pedido de cada movimentação, por {@link Movimento#id}. Sem entrada: não veio de pedido, o pedido não existe
     * mais, ou a comanda teve vários e o SKU não aponta um só.
     */
    Map<Long, PedidoDoMovimento> pedidosDe(Collection<Movimento> movimentos);

    /**
     * @param sessao {@code true}: não há movimentação; as linhas são os itens vendidos, líquidos do reembolso
     * @param de     nulo: sem limite, como {@code ate} (exclusivo)
     * @param tipos  vazio: todos
     */
    record FiltroMovimentos(Collection<String> skus, boolean sessao, Instant de, Instant ate,
            Set<CategoriaMovimento> tipos, String warehouseCode) {
    }

    /** @param id o da movimentação ou, na sessão, o do item do pedido */
    record Movimento(long id, String sku, String warehouseCode, String type, BigDecimal quantity, String reason,
            String username, Instant createdAt, String lotCode, BigDecimal unitCost, String originType,
            Long originId, Long goodsReceiptId, BigDecimal balanceBefore, BigDecimal balanceAfter,
            CategoriaMovimento categoria) {
    }

    /** @param customerName nulo sem cliente ou com cadastro excluído */
    record PedidoDoMovimento(Long orderId, String orderNumber, Long customerId, String customerName) {
    }

    /** @param kit nulo para o que não está no catálogo (sessão, produto apagado) */
    record Junto(String sku, String nomeCatalogo, String nomeItem, String imageUrl, Boolean kit, long pedidos) {
    }

    record Saldo(BigDecimal quantidade, BigDecimal disponivel) {
    }

    /** @param falta soma de {@code mínimo − saldo}, SKU a SKU: a sobra de um não cobre a falta do outro */
    record Reposicao(BigDecimal minimo, BigDecimal falta) {
    }

    /**
     * @param nomeCadastro nome da faixa ou do adicional; nulo sem cadastro
     * @param nomeItem     nome congelado na venda mais recente; nulo se nunca vendeu
     */
    record Sessao(String nomeCadastro, BigDecimal preco, String marcas, Boolean ativo, String nomeItem) {
    }
}
