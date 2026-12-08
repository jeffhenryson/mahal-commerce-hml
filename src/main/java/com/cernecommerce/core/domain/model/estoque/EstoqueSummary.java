package com.cernecommerce.core.domain.model.estoque;

import java.math.BigDecimal;

/**
 * Resumo pré-calculado do catálogo de estoque — números agregados que várias telas do admin
 * precisavam recalcular do zero baixando o catálogo inteiro (badge de alertas na shell do
 * Estoque, tela de Alertas de Reposição, KPIs do topo do Catálogo de Produtos, painel de Estoque
 * do Dashboard). Ver {@code EstoqueUseCase.getSummary}.
 *
 * @param totalProdutos quantidade de SKUs pai no catálogo, ativos ou não — KPI de tamanho do
 *        catálogo, distinto de "vendável agora". Sem os itens de uso do salão (EST-F055).
 * @param totalVariantes quantidade de variações (SKU filho) em todo o catálogo, sem as dos itens
 *        de uso do salão.
 * @param valorEstoqueCusto soma de {@code quantity * custo efetivo} de todo saldo em todos os
 *        depósitos — custo efetivo é o custo médio ponderado (EST-F007) quando existe, com
 *        fallback para o {@code costPrice} manual do produto. Saldo sem nenhum custo conhecido
 *        contribui zero, não envenena a soma.
 * @param alertasCriticos quantidade de pares SKU/depósito em {@link AlertSeverity#CRITICO}.
 * @param alertasAtencao quantidade de pares SKU/depósito em {@link AlertSeverity#ABAIXO} ou
 *                       {@link AlertSeverity#NO_LIMITE}.
 * @param categoriaComMaisProdutos categoria com mais produtos vinculados, ou {@code null} se
 *        nenhum produto está vinculado a uma categoria.
 * @param totalItensSalao EST-F055 — quantidade de itens de uso do salão publicados. Eles ficam fora
 *        de {@code totalProdutos}, mas o saldo deles entra em {@code valorEstoqueCusto}.
 */
public record EstoqueSummary(long totalProdutos, long totalVariantes, BigDecimal valorEstoqueCusto,
        long alertasCriticos, long alertasAtencao, CategoryProductCount categoriaComMaisProdutos,
        long totalItensSalao) {

    /** Forma anterior ao EST-F055, sem itens do salão — mantida para quem já a usa. */
    public EstoqueSummary(long totalProdutos, long totalVariantes, BigDecimal valorEstoqueCusto,
            long alertasCriticos, long alertasAtencao, CategoryProductCount categoriaComMaisProdutos) {
        this(totalProdutos, totalVariantes, valorEstoqueCusto, alertasCriticos, alertasAtencao,
                categoriaComMaisProdutos, 0L);
    }
}
