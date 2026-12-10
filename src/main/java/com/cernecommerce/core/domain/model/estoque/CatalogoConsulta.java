package com.cernecommerce.core.domain.model.estoque;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/**
 * Filtros da lista do catálogo resolvida no servidor (PROMPT_BACKEND_CATALOGO_LISTA §1). Todos se
 * combinam com E; dentro de um mesmo parâmetro de lista ({@code category}, {@code situacao}, ...) vale
 * qualquer um dos valores.
 *
 * <p>Campo nulo, lista vazia ou flag {@code false} não filtra. As flags só filtram quando vêm
 * {@code true}, porque é só assim que o front as manda.</p>
 *
 * @param base           os filtros de sempre ({@link ProductFilter}), sem categoria e marca, que aqui
 *                       são listas
 * @param categorias     nomes de categoria, já em minúsculas (igualdade sem caixa, como antes)
 * @param marcas         nomes de marca, já em minúsculas
 * @param situacao       a coluna Status do front; {@code EXCLUIDO} traz os arquivados junto
 * @param warehouseCode  armazém do saldo e da cobertura ({@code depositoId} vence {@code warehouseCode})
 * @param vendasDe       primeiro dia comercial da janela de vendas
 * @param vendasAte      último dia comercial da janela de vendas (inclusivo)
 */
public record CatalogoConsulta(
        ProductFilter base,
        List<String> categorias,
        List<String> marcas,
        Set<Situacao> situacao,
        Set<EstoqueSituacao> estoqueSituacao,
        Integer semVendaDias,
        boolean nuncaVendido,
        boolean emAlta,
        boolean semFoto,
        boolean semCusto,
        boolean semEan,
        boolean semCategoria,
        boolean semMarca,
        boolean margemBaixa,
        boolean margemNegativa,
        boolean promocao,
        boolean superPromo,
        Set<Canal> canal,
        boolean comVariacoes,
        boolean essencia,
        boolean itemSalao,
        boolean produtoTeste,
        Faixa preco,
        Faixa custo,
        Faixa margem,
        Faixa estoque,
        Faixa cobertura,
        Faixa vendidos,
        Long fornecedorId,
        String warehouseCode,
        LocalDate vendasDe,
        LocalDate vendasAte,
        LocalDate cadastradoDe,
        LocalDate cadastradoAte,
        LocalDate ultimaVendaDe,
        LocalDate ultimaVendaAte,
        Atributo atributo) {

    public CatalogoConsulta {
        base = base == null ? ProductFilter.EMPTY : base;
        categorias = categorias == null ? List.of() : List.copyOf(categorias);
        marcas = marcas == null ? List.of() : List.copyOf(marcas);
        situacao = situacao == null ? Set.of() : Set.copyOf(situacao);
        estoqueSituacao = estoqueSituacao == null ? Set.of() : Set.copyOf(estoqueSituacao);
        canal = canal == null ? Set.of() : Set.copyOf(canal);
        preco = Faixa.ouVazia(preco);
        custo = Faixa.ouVazia(custo);
        margem = Faixa.ouVazia(margem);
        estoque = Faixa.ouVazia(estoque);
        cobertura = Faixa.ouVazia(cobertura);
        vendidos = Faixa.ouVazia(vendidos);
    }

    /** Há janela de vendas? Sem ela, os campos de venda vêm nulos e os filtros de janela não se aplicam. */
    public boolean temJanela() {
        return vendasDe != null && vendasAte != null;
    }

    /** Status do produto como o front mostra. */
    public enum Situacao {
        /** ativo com saldo &gt; 0 */
        ATIVO,
        /** ativo com saldo &le; 0 */
        SEM_ESTOQUE,
        /** {@code active = false} */
        INATIVO,
        /** arquivado */
        EXCLUIDO
    }

    public enum EstoqueSituacao {
        /** saldo no nível crítico do ponto de reposição (o mesmo de Alertas de Reposição) */
        CRITICO,
        ZERADO,
        NEGATIVO,
        /** cobertura acima de {@link #COBERTURA_EXCESSO_DIAS} dias */
        EXCESSO;

        public static final int COBERTURA_EXCESSO_DIAS = 90;
    }

    public enum Canal {
        PDV,
        MARKETPLACE,
        SALAO,
        FORA_MARKETPLACE
    }

    /** Faixa fechada; qualquer ponta nula fica aberta. */
    public record Faixa(BigDecimal min, BigDecimal max) {

        public static final Faixa VAZIA = new Faixa(null, null);

        static Faixa ouVazia(Faixa f) {
            return f == null ? VAZIA : f;
        }

        public boolean vazia() {
            return min == null && max == null;
        }
    }

    /** Atributo de variação, como {@code Sabor:Uva}; a comparação ignora acento e caixa. */
    public record Atributo(String nome, String valor) {
    }
}
