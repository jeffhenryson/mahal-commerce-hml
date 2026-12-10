package com.cernecommerce.core.ports.out.estoque;

import com.cernecommerce.core.domain.model.estoque.teste.MovimentoTeste;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Leitura do catálogo e do histórico de estoque para os testes de produto. */
public interface ProdutoTesteDadosQuery {

    /**
     * @param custo     {@code cost_price} do produto (para entrada sem custo)
     * @param variantes vazia em produto sem variações
     */
    record ProdutoInfo(Long id, String sku, String nome, String marca, String categoria, String imagemUrl,
            BigDecimal custo, boolean testProduct, boolean ativo, Instant criadoEm, List<Variante> variantes) {

        /** O SKU do pai e os das variações: todos os que se movimentam. */
        public List<String> skus() {
            List<String> todos = new java.util.ArrayList<>();
            todos.add(sku);
            variantes.forEach(v -> todos.add(v.sku()));
            return todos;
        }
    }

    record Variante(String sku, String nome) {
    }

    /** O produto do SKU (do pai ou de uma variação). */
    Optional<ProdutoInfo> produto(String sku);

    Map<Long, ProdutoInfo> produtos(Collection<Long> productIds);

    /**
     * As movimentações dos SKUs do produto desde {@code desde}, já classificadas (§2 do prompt), com o preço da
     * venda e o total do pedido. Transferência entre depósitos fica de fora.
     */
    List<MovimentoTeste> movimentos(ProdutoInfo produto, Instant desde);

    /** Saldo físico da loja (soma dos depósitos) por SKU do produto. */
    Map<String, BigDecimal> saldo(ProdutoInfo produto);

    /**
     * A primeira ENTRADA de lote (compra, ajuste de entrada, estoque inicial) de qualquer SKU do produto, a partir de
     * {@code desde} (nulo = desde sempre).
     */
    Optional<Instant> primeiraEntrada(ProdutoInfo produto, Instant desde);
}
