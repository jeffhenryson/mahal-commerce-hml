package com.cernecommerce.core.domain.model.crm;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * O bloco {@code oportunidade} de cada cliente na lista com {@code ?oportunidade=}.
 *
 * @param diasSemComprar   nulo em quem nunca comprou
 * @param diasAtraso       dias além do intervalo dele; nulo sem intervalo ou dentro do prazo
 * @param gastoMedioMensal gasto em 12 meses dividido pelos meses desde a primeira compra na janela, no mínimo 1
 * @param faltaParaTopo    nulo em quem já está entre os maiores compradores e quando não há nenhum
 */
public record DadosOportunidade(Integer diasSemComprar, Integer diasAtraso, BigDecimal gastoMedioMensal,
        BigDecimal gasto90d, int pedidos90d, BigDecimal faltaParaTopo, PrimeiraCompra primeiraCompra,
        ProdutoFavorito produtoFavorito, LocalDate fiadoVencidoDesde) {

    /** @param valor líquido; @param itens sem os que foram todos devolvidos */
    public record PrimeiraCompra(LocalDate em, BigDecimal valor, List<String> itens) {
    }

    /** O de mais pedidos e, no empate, de maior gasto. Sessão e adicional não contam. */
    public record ProdutoFavorito(String sku, String nome) {
    }

    /** Os que são buscados só para a página. */
    public record Detalhes(PrimeiraCompra primeiraCompra, ProdutoFavorito produtoFavorito) {
        public static final Detalhes NENHUM = new Detalhes(null, null);
    }

    public DadosOportunidade com(Detalhes d) {
        return new DadosOportunidade(diasSemComprar, diasAtraso, gastoMedioMensal, gasto90d, pedidos90d,
                faltaParaTopo, d.primeiraCompra(), d.produtoFavorito(), fiadoVencidoDesde);
    }

    /** Para quem não tem {@code RECEIVABLE_READ}. */
    public DadosOportunidade semFiado() {
        return new DadosOportunidade(diasSemComprar, diasAtraso, gastoMedioMensal, gasto90d, pedidos90d,
                faltaParaTopo, primeiraCompra, produtoFavorito, null);
    }
}
