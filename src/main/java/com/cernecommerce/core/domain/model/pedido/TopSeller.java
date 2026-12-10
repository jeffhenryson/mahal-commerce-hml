package com.cernecommerce.core.domain.model.pedido;

import java.math.BigDecimal;

/**
 * Card do carrossel "Mais vendidos" do Dashboard: o item do ranking ({@link OrderSummary.TopProduct}) mais
 * o que a tela mostra ao lado — capa, marca, categoria, estoque frente ao mínimo e a posição no período
 * anterior equivalente (tendência).
 *
 * @param type             {@code PRODUTO} (balcão/app), {@code SESSAO} (sessão e adicional de salão) ou
 *                         {@code ESSENCIA} (sabor mais usado nas sessões)
 * @param stock            saldo disponível somado nos depósitos (pool único); nulo em sessão e em SKU sem saldo
 *                         cadastrado (kit de receita)
 * @param minStock         estoque mínimo (ponto de reposição); nulo sem ponto cadastrado
 * @param previousPosition posição (1 = primeiro) no período anterior; nulo = não estava no ranking, ou o
 *                         período anterior não foi pedido
 * @param testProduct      produto (ou o pai da variação) em teste — selo "Em teste" no card
 */
public record TopSeller(OrderSummary.TopProduct product, Type type, String imageUrl, String brand,
        String categoryName, BigDecimal stock, BigDecimal minStock, BigDecimal criticalStock,
        Integer previousPosition, boolean testProduct) {

    public TopSeller(OrderSummary.TopProduct product, Type type, String imageUrl, String brand,
            String categoryName, BigDecimal stock, BigDecimal minStock, BigDecimal criticalStock,
            Integer previousPosition) {
        this(product, type, imageUrl, brand, categoryName, stock, minStock, criticalStock, previousPosition, false);
    }

    public enum Type { PRODUTO, SESSAO, ESSENCIA }

    /** O que o catálogo sabe de um SKU (pai ou variação), lido em lote para os itens do ranking. */
    public record CatalogInfo(String name, String imageUrl, String brand, String categoryName, BigDecimal stock,
            BigDecimal minStock, BigDecimal criticalStock, boolean testProduct) {

        public CatalogInfo(String name, String imageUrl, String brand, String categoryName, BigDecimal stock,
                BigDecimal minStock, BigDecimal criticalStock) {
            this(name, imageUrl, brand, categoryName, stock, minStock, criticalStock, false);
        }
    }
}
