package com.cernecommerce.core.domain.model.dashboard;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AtividadeTest {

    private static final Instant T0 = Instant.parse("2026-12-02T20:00:00Z");

    private static Atividade.Venda venda(long id, String valor, String canal, String cliente, int minutosAtras) {
        return new Atividade.Venda(id, new BigDecimal(valor), canal, cliente, T0.minusSeconds(minutosAtras * 60L));
    }

    private static Atividade.Evento evento(String acao, String valor, String cliente, String produto, int minutosAtras) {
        return new Atividade.Evento(acao, T0.minusSeconds(minutosAtras * 60L),
                valor == null ? null : new BigDecimal(valor), cliente, produto, null);
    }

    @Test
    void traduzEventosEmFrases() {
        List<Atividade.Item> feed = Atividade.montar(
                List.of(venda(1, "52.57", "BALCAO", null, 1)),
                List.of(evento("CASHBACK_EARNED", "1.58", "Jefferson Henryson", null, 2),
                        evento("STOCK_BELOW_REORDER_POINT", null, null, "Piteira Murano", 30),
                        evento("RECEIVABLE_CREATED", "30.00", "Ana", null, 40)),
                10);

        assertThat(feed).extracting(Atividade.Item::frase).containsExactly(
                "Venda de R$ 52,57 no balcão",
                "Cashback de R$ 1,58 para Jefferson",
                "Estoque baixo: Piteira Murano",
                "Marcado de R$ 30,00 para Ana");
        assertThat(feed).extracting(Atividade.Item::link).doesNotContainNull();
    }

    @Test
    void agrupaVendasSeguidasDoMesmoCanalEm5Min() {
        List<Atividade.Item> feed = Atividade.montar(List.of(
                venda(1, "10.00", "BALCAO", null, 0),
                venda(2, "20.00", "BALCAO", null, 2),
                venda(3, "30.00", "BALCAO", null, 4),
                venda(4, "40.00", "MESA", null, 5),
                venda(5, "5.00", "BALCAO", null, 30)), List.of(), 10);

        assertThat(feed).extracting(Atividade.Item::frase, Atividade.Item::agrupados).containsExactly(
                org.assertj.core.groups.Tuple.tuple("3 vendas no balcão em 4 min", 3),
                org.assertj.core.groups.Tuple.tuple("Venda de R$ 40,00 na mesa", 1),
                org.assertj.core.groups.Tuple.tuple("Venda de R$ 5,00 no balcão", 1));
        assertThat(feed.get(0).valor()).isEqualByComparingTo("60.00");
    }

    @Test
    void agrupaAlertasDeEstoque() {
        List<Atividade.Item> feed = Atividade.montar(List.of(), List.of(
                evento("STOCK_BELOW_REORDER_POINT", null, null, "Piteira Murano", 0),
                evento("STOCK_BELOW_REORDER_POINT", null, null, "Carvão", 0),
                evento("STOCK_BELOW_REORDER_POINT", null, null, "Essência Uva", 1)), 10);

        assertThat(feed).singleElement().extracting(Atividade.Item::frase)
                .isEqualTo("Estoque baixo: Piteira Murano e mais 2");
    }

    @Test
    void acaoForaDaListaNaoEntraENenhumCodigoAparece() {
        List<Atividade.Item> feed = Atividade.montar(List.of(),
                List.of(evento("LOGIN_SUCCESS", null, null, null, 0), evento("ORDER_CANCELLED", null, null, null, 1)),
                10);

        assertThat(feed).extracting(Atividade.Item::frase).containsExactly("Pedido cancelado");
        assertThat(feed).allSatisfy(i -> assertThat(i.frase()).doesNotMatch(".*[A-Z]{3,}_[A-Z_]+.*"));
    }

    @Test
    void respeitaOLimite() {
        List<Atividade.Item> feed = Atividade.montar(List.of(
                venda(1, "1.00", "BALCAO", null, 0), venda(2, "1.00", "MESA", null, 10),
                venda(3, "1.00", "BALCAO", null, 20)), List.of(), 2);
        assertThat(feed).hasSize(2);
    }

    private static Atividade.Evento comDetalhes(String acao, String valor, String cliente, String produto,
            java.util.Map<String, String> detalhes) {
        return new Atividade.Evento(acao, T0, valor == null ? null : new BigDecimal(valor), cliente, produto, null,
                detalhes);
    }

    @Test
    void metaLimiteEProdutoTesteViramFrases() {
        List<Atividade.Item> feed = Atividade.montar(List.of(), List.of(
                comDetalhes("SALES_GOAL_UPDATED", "5000.00", null, null,
                        java.util.Map.of("month", "2026-12", "amount", "5000.00", "previousAmount", "4000.00",
                                "closedMonth", "false")),
                comDetalhes("SALES_GOAL_UPDATED", "4500.00", null, null,
                        java.util.Map.of("month", "2026-11", "amount", "4500.00", "closedMonth", "true")),
                comDetalhes("CUSTOMER_CREDIT_LIMIT_CHANGED", null, "Fernanda Alves", null,
                        java.util.Map.of("channel", "TOTAL", "before", "100.00", "after", "200.00")),
                comDetalhes("CUSTOMER_CREDIT_LIMIT_CHANGED", null, "Fernanda Alves", null,
                        java.util.Map.of("channel", "BALCAO", "after", "150.50")),
                comDetalhes("PRODUCT_TEST_FLAG_CHANGED", null, null, "Piteira Gold",
                        java.util.Map.of("sku", "PIT-GOLD", "testProduct", "true"))), 10);

        assertThat(feed).extracting(Atividade.Item::frase).containsExactly(
                "Meta de dezembro alterada: R$ 4.000 → R$ 5.000",
                "Meta de novembro definida em R$ 4.500 (mês já fechado)",
                "Limite de crédito de Fernanda Alves: R$ 100 → R$ 200",
                "Limite de crédito no balcão de Fernanda Alves: sem limite → R$ 150,50",
                "Piteira Gold marcado como Produto teste — sai dos indicadores");
        assertThat(feed).allSatisfy(i -> assertThat(i.frase()).doesNotMatch(".*[A-Z]{3,}_[A-Z_]+.*"));
    }

    @Test
    void acaoDoFeedSemFraseCaiNoTextoGenerico() {
        Atividade.Item item = Atividade.traduzir(comDetalhes("ACAO_NOVA", null, null, null, null));
        assertThat(item.frase()).isEqualTo("Alteração registrada");
        assertThat(item.tipo()).isEqualTo(Atividade.Tipo.OUTRO);
    }
}
