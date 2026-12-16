package com.cernecommerce.core.domain.model.estoque;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Campos calculados de um produto na lista do catálogo (PROMPT_BACKEND_CATALOGO_LISTA §2). Só existem
 * na lista: o detalhe do produto não os traz.
 *
 * @param estoqueAtual            saldo no armazém; produto com variações = soma das variações; kit de
 *                                receita = quantos dá para montar
 * @param vendidosPeriodo         unidades vendidas na janela; nulo sem janela
 * @param vendidosPeriodoAnterior unidades na janela anterior, de mesmo tamanho; nulo sem janela
 * @param faturamentoPeriodo      receita líquida dos itens na janela; nulo sem janela
 * @param ultimaVendaEm           última venda de sempre, não só da janela
 * @param coberturaDias           saldo ÷ venda média diária na janela; nulo sem venda; 0 com saldo &le; 0
 * @param lucroUnidade            preço efetivo − custo; nulo sem custo
 * @param valorEstoque            {@code max(saldo, 0) × custo}; 0 sem custo
 * @param busca                   nota, variação casada e termos casados; nulo sem {@code search}
 */
public record CatalogoMetricas(
        long productId,
        BigDecimal estoqueAtual,
        BigDecimal vendidosPeriodo,
        BigDecimal vendidosPeriodoAnterior,
        BigDecimal faturamentoPeriodo,
        Instant ultimaVendaEm,
        BigDecimal coberturaDias,
        BigDecimal lucroUnidade,
        BigDecimal valorEstoque,
        Instant createdAt,
        Instant updatedAt,
        boolean testProduct,
        com.cernecommerce.core.domain.model.estoque.busca.BuscaDoItem busca) {

    /** Mesma forma, sem a busca. */
    public CatalogoMetricas(long productId, BigDecimal estoqueAtual, BigDecimal vendidosPeriodo,
            BigDecimal vendidosPeriodoAnterior, BigDecimal faturamentoPeriodo, Instant ultimaVendaEm,
            BigDecimal coberturaDias, BigDecimal lucroUnidade, BigDecimal valorEstoque, Instant createdAt,
            Instant updatedAt, boolean testProduct) {
        this(productId, estoqueAtual, vendidosPeriodo, vendidosPeriodoAnterior, faturamentoPeriodo, ultimaVendaEm,
                coberturaDias, lucroUnidade, valorEstoque, createdAt, updatedAt, testProduct, null);
    }

    public CatalogoMetricas comBusca(com.cernecommerce.core.domain.model.estoque.busca.BuscaDoItem novaBusca) {
        return new CatalogoMetricas(productId, estoqueAtual, vendidosPeriodo, vendidosPeriodoAnterior,
                faturamentoPeriodo, ultimaVendaEm, coberturaDias, lucroUnidade, valorEstoque, createdAt, updatedAt,
                testProduct, novaBusca);
    }
}
