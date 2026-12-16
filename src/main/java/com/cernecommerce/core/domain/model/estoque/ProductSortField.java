package com.cernecommerce.core.domain.model.estoque;

/**
 * Campos pelos quais o catálogo pode ser ordenado.
 *
 * <p>É uma <b>lista fechada</b> e não um nome de coluna vindo do request: ordenação montada por
 * concatenação de string é injeção de SQL disfarçada de conveniência. A tradução de cada valor
 * para o nome do atributo JPA fica no adapter de persistência, para o domínio não precisar
 * conhecer o mapeamento.</p>
 */
public enum ProductSortField {
    ID,
    NAME,
    SALE_PRICE,
    // Catálogo › lista no servidor (PROMPT_BACKEND_CATALOGO_LISTA): só a consulta do catálogo
    // (CatalogoListaQuery) ordena por estes, porque dependem de preço calculado, saldo e vendas.
    PRECO_CUSTO,
    MARGEM_PERCENT,
    LUCRO_UNIDADE,
    ESTOQUE,
    VALOR_ESTOQUE,
    COBERTURA_DIAS,
    VENDIDOS_PERIODO,
    FATURAMENTO_PERIODO,
    ULTIMA_VENDA,
    CREATED_AT,
    UPDATED_AT,
    /**
     * Busca de produtos (PROMPT_BACKEND_BUSCA_PRODUTOS §3.3): nota da busca, depois unidades vendidas em 30 dias,
     * depois nome; a direção é ignorada. Sem {@code search}, vale {@code NAME ASC}.
     */
    RELEVANCIA;

    /** Os três de sempre, que a listagem JPA ({@code ProductRepository.findAll}) sabe ordenar. */
    public boolean basico() {
        return this == ID || this == NAME || this == SALE_PRICE;
    }
}
