package com.cernecommerce.adapter.out.persistence.repository;

/**
 * V219 — "venda de teste": pedido com qualquer item de Produto teste ({@code product.test_product}),
 * pelo SKU do produto ou de uma variação dele. Sai de todos os números de Indicadores e do Dashboard;
 * a lista de pedidos, o caixa e o financeiro do caixa continuam vendo o pedido.
 *
 * <p>Um predicado só, em JPQL e em SQL, para que toda consulta de faturamento exclua a mesma coisa.
 * É calculado na consulta — marcar o produto vale também para o passado, e desmarcar devolve.</p>
 */
public final class VendaTeste {

    private VendaTeste() {
    }

    /**
     * Para {@code @Query} com o pedido no alias {@code o}: começa com {@code AND} e termina em quebra de
     * linha, para ser emendado entre dois text blocks.
     */
    public static final String JPQL_O = """
              AND NOT EXISTS (SELECT 1 FROM OrderItemEntity vt_i WHERE vt_i.order = o
                   AND (vt_i.sku IN (SELECT vt_p.sku FROM ProductEntity vt_p WHERE vt_p.testProduct = true)
                     OR vt_i.sku IN (SELECT vt_v.sku FROM ProductVariantEntity vt_v
                                     WHERE vt_v.product.testProduct = true)))
            """;

    /** {@link #JPQL_O} para um alias qualquer do {@code OrderEntity}. */
    public static String jpql(String orderAlias) {
        return " AND NOT EXISTS (SELECT 1 FROM OrderItemEntity vt_i WHERE vt_i.order = " + orderAlias
                + " AND (vt_i.sku IN (SELECT vt_p.sku FROM ProductEntity vt_p WHERE vt_p.testProduct = true)"
                + " OR vt_i.sku IN (SELECT vt_v.sku FROM ProductVariantEntity vt_v"
                + " WHERE vt_v.product.testProduct = true))) ";
    }

    /** SQL nativo: {@code idColumn} é a coluna do id do pedido (ex.: {@code o.id}). */
    public static String sql(String idColumn) {
        return " AND NOT EXISTS (SELECT 1 FROM order_item vt_i WHERE vt_i.order_id = " + idColumn
                + " AND (vt_i.sku IN (SELECT vt_p.sku FROM product vt_p WHERE vt_p.test_product = TRUE)"
                + " OR vt_i.sku IN (SELECT vt_v.sku FROM product_variant vt_v"
                + " JOIN product vt_vp ON vt_vp.id = vt_v.product_id WHERE vt_vp.test_product = TRUE))) ";
    }
}
