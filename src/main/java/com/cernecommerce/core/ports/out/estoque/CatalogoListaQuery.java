package com.cernecommerce.core.ports.out.estoque;

import com.cernecommerce.core.domain.model.PageResult;
import com.cernecommerce.core.domain.model.SortDirection;
import com.cernecommerce.core.domain.model.estoque.CatalogoConsulta;
import com.cernecommerce.core.domain.model.estoque.CatalogoMetricas;
import com.cernecommerce.core.domain.model.estoque.ProductSortField;
import com.cernecommerce.core.domain.model.estoque.busca.Sinonimos;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Lista do catálogo filtrada, ordenada e paginada no banco, com saldo e vendas por produto
 * (PROMPT_BACKEND_CATALOGO_LISTA). Devolve só os ids da página, na ordem, e os campos calculados; o
 * produto em si continua vindo de {@link ProductRepository}.
 */
public interface CatalogoListaQuery {

    PageResult<CatalogoMetricas> listar(Pedido pedido);

    /**
     * A consulta com tudo já resolvido pelo serviço: armazém, instantes pelo dia comercial e limite de
     * margem. Os instantes "até" são exclusivos.
     *
     * @param warehouseId       armazém do saldo; nulo soma todos os armazéns
     * @param vendasDe          início da janela; nulo = sem janela
     * @param vendasAte         fim exclusivo da janela
     * @param anteriorDe        início da janela anterior, de mesmo tamanho, que termina em {@code vendasDe}
     * @param diasJanela        dias da janela, para a venda média diária da cobertura
     * @param agora             referência do "sem venda há N dias" e do "cadastrado há mais de N dias"
     * @param limiteMargemBaixa margem percentual abaixo da qual {@code margemBaixa} pega o produto
     * @param aproximada        busca de produtos: a passada tolerante a erro de digitação (fallback), em que
     *                          palavras de 4 letras ou mais casam por semelhança de trigramas
     */
    record Pedido(
            CatalogoConsulta consulta,
            Long warehouseId,
            Instant vendasDe,
            Instant vendasAte,
            Instant anteriorDe,
            int diasJanela,
            Instant cadastradoDe,
            Instant cadastradoAte,
            Instant ultimaVendaDe,
            Instant ultimaVendaAte,
            Instant agora,
            BigDecimal limiteMargemBaixa,
            int page,
            int size,
            ProductSortField sort,
            SortDirection direction,
            boolean aproximada,
            Sinonimos sinonimos) {

        public Pedido {
            sinonimos = sinonimos == null ? Sinonimos.NENHUM : sinonimos;
        }

        public Pedido(CatalogoConsulta consulta, Long warehouseId, Instant vendasDe, Instant vendasAte,
                Instant anteriorDe, int diasJanela, Instant cadastradoDe, Instant cadastradoAte, Instant ultimaVendaDe,
                Instant ultimaVendaAte, Instant agora, BigDecimal limiteMargemBaixa, int page, int size,
                ProductSortField sort, SortDirection direction, boolean aproximada) {
            this(consulta, warehouseId, vendasDe, vendasAte, anteriorDe, diasJanela, cadastradoDe, cadastradoAte,
                    ultimaVendaDe, ultimaVendaAte, agora, limiteMargemBaixa, page, size, sort, direction, aproximada,
                    Sinonimos.NENHUM);
        }

        /** Mesma forma, na passada exata da busca. */
        public Pedido(CatalogoConsulta consulta, Long warehouseId, Instant vendasDe, Instant vendasAte,
                Instant anteriorDe, int diasJanela, Instant cadastradoDe, Instant cadastradoAte, Instant ultimaVendaDe,
                Instant ultimaVendaAte, Instant agora, BigDecimal limiteMargemBaixa, int page, int size,
                ProductSortField sort, SortDirection direction) {
            this(consulta, warehouseId, vendasDe, vendasAte, anteriorDe, diasJanela, cadastradoDe, cadastradoAte,
                    ultimaVendaDe, ultimaVendaAte, agora, limiteMargemBaixa, page, size, sort, direction, false);
        }

        /** O mesmo pedido, na passada aproximada. */
        public Pedido aproximado() {
            return new Pedido(consulta, warehouseId, vendasDe, vendasAte, anteriorDe, diasJanela, cadastradoDe,
                    cadastradoAte, ultimaVendaDe, ultimaVendaAte, agora, limiteMargemBaixa, page, size, sort,
                    direction, true, sinonimos);
        }

        /** O mesmo pedido, expandindo as palavras da busca pelos sinônimos dados (fatia D). */
        public Pedido comSinonimos(Sinonimos s) {
            return new Pedido(consulta, warehouseId, vendasDe, vendasAte, anteriorDe, diasJanela, cadastradoDe,
                    cadastradoAte, ultimaVendaDe, ultimaVendaAte, agora, limiteMargemBaixa, page, size, sort,
                    direction, aproximada, s);
        }

        public boolean temJanela() {
            return vendasDe != null && vendasAte != null;
        }
    }
}
