package com.cernecommerce.adapter.in.dtos.request;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Parâmetros novos de {@code GET /estoque/products} (PROMPT_BACKEND_CATALOGO_LISTA §1). Todos opcionais e
 * em texto: quem converte e valida é {@code CatalogoFiltroParser}, que responde 400 {@code INVALID_FILTER}
 * com o nome do parâmetro em vez do erro genérico de conversão.
 *
 * <p>Listas separadas por vírgula; datas {@code yyyy-MM-dd} em dias comerciais da loja; valores em reais.
 * As flags só filtram com {@code true}.</p>
 */
public record CatalogoListaParams(
        @Schema(description = "Primeiro dia da janela de vendas (com vendasAte)", example = "2026-11-09")
        String vendasDe,
        @Schema(description = "Último dia da janela de vendas, inclusivo (com vendasDe)", example = "2026-12-08")
        String vendasAte,
        @Schema(description = "Armazém do saldo e da cobertura. Sem ele, o armazém padrão")
        String warehouseCode,
        @Schema(description = "Código do armazém; vence warehouseCode se vierem os dois")
        String depositoId,
        @Schema(description = "Lista de ATIVO, SEM_ESTOQUE, INATIVO, EXCLUIDO. EXCLUIDO traz os arquivados")
        String situacao,
        @Schema(description = "Lista de CRITICO, ZERADO, NEGATIVO, EXCESSO (cobertura > 90 dias)")
        String estoqueSituacao,
        @Schema(description = "Última venda há mais de N dias ou nunca vendido, cadastrado há mais de N dias")
        String semVendaDias,
        @Schema(description = "Nenhuma venda desde o cadastro") String nuncaVendido,
        @Schema(description = "vendidosPeriodo >= 1,5 × vendidosPeriodoAnterior e >= 3 (exige a janela)")
        String emAlta,
        @Schema(description = "Sem imageUrl e sem images") String semFoto,
        @Schema(description = "costPrice nulo ou 0") String semCusto,
        @Schema(description = "Sem barcode; com variações, alguma variação ativa sem barcode") String semEan,
        @Schema(description = "categoryId nulo") String semCategoria,
        @Schema(description = "brandId nulo") String semMarca,
        @Schema(description = "marginPercent abaixo de precificacao.margem.baixa-percent (padrão 20)")
        String margemBaixa,
        @Schema(description = "effectivePrice < costPrice") String margemNegativa,
        @Schema(description = "onSale") String promocao,
        @Schema(description = "superPromo") String superPromo,
        @Schema(description = "Lista de PDV, MARKETPLACE, SALAO, FORA_MARKETPLACE") String canal,
        @Schema(description = "Tem variações ativas") String comVariacoes,
        @Schema(description = "Produto de sessão ou de categoria marcada como essência") String essencia,
        @Schema(description = "type = USO_SALAO") String itemSalao,
        @Schema(description = "Produto teste") String produtoTeste,
        @Schema(description = "effectivePrice mínimo") String precoMin,
        @Schema(description = "effectivePrice máximo") String precoMax,
        @Schema(description = "costPrice mínimo") String custoMin,
        @Schema(description = "costPrice máximo") String custoMax,
        @Schema(description = "marginPercent mínima (%); sem custo fica fora") String margemMin,
        @Schema(description = "marginPercent máxima (%); sem custo fica fora") String margemMax,
        @Schema(description = "Saldo mínimo no armazém") String estoqueMin,
        @Schema(description = "Saldo máximo no armazém") String estoqueMax,
        @Schema(description = "coberturaDias mínima (exige a janela)") String coberturaMin,
        @Schema(description = "coberturaDias máxima (exige a janela)") String coberturaMax,
        @Schema(description = "Unidades vendidas na janela, mínimo (exige a janela)") String vendidosMin,
        @Schema(description = "Unidades vendidas na janela, máximo (exige a janela)") String vendidosMax,
        @Schema(description = "Fornecedor da última compra do produto") String fornecedorId,
        @Schema(description = "Cadastrado a partir deste dia") String cadastradoDe,
        @Schema(description = "Cadastrado até este dia, inclusivo") String cadastradoAte,
        @Schema(description = "Última venda a partir deste dia") String ultimaVendaDe,
        @Schema(description = "Última venda até este dia, inclusivo") String ultimaVendaAte,
        @Schema(description = "Variação ativa com o atributo, sem acento e sem caixa", example = "Sabor:Uva")
        String atributo,
        @Schema(description = "Busca de produtos: inclui inativos e arquivados. Se vier `situacao`, ela manda e este "
                + "parâmetro é ignorado")
        String incluirInativos,
        @Schema(description = "Busca de produtos: `false` desliga o fallback tolerante a erro de digitação. O padrão "
                + "é ligado")
        String aproximada) {

    /** Sem nenhum parâmetro: quem chama {@code listProducts} direto (o assistente) passa {@code null}. */
    public static CatalogoListaParams vazio() {
        var componentes = CatalogoListaParams.class.getRecordComponents();
        Class<?>[] tipos = new Class<?>[componentes.length];
        for (int i = 0; i < componentes.length; i++) {
            tipos[i] = componentes[i].getType();
        }
        try {
            return CatalogoListaParams.class.getDeclaredConstructor(tipos).newInstance(new Object[componentes.length]);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Veio algum parâmetro novo? Sem nenhum, a lista é a de sempre. */
    public boolean algumPreenchido() {
        for (var c : CatalogoListaParams.class.getRecordComponents()) {
            try {
                Object v = c.getAccessor().invoke(this);
                if (v instanceof String s && !s.isBlank()) {
                    return true;
                }
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }
        return false;
    }
}
