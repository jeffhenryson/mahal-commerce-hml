package com.cernecommerce.core.domain.model.crm;

import com.cernecommerce.core.domain.model.crm.PadraoDeCompra.Item;
import com.cernecommerce.core.domain.model.crm.PadraoDeCompra.Pedido;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PadraoDeCompraTest {

    /** Horário de Brasília = UTC−3. */
    private static Pedido pedido(String utc, String canal, String valor) {
        return new Pedido(Instant.parse(utc), canal, new BigDecimal(valor));
    }

    @Test
    void comprasPorMes_dozeMesesComZeros_eViradaDoAno() {
        List<Pedido> pedidos = List.of(
                pedido("2026-01-15T15:00:00Z", "BALCAO", "10.00"),
                // 01/01 às 01h UTC ainda é 31/12 na loja.
                pedido("2026-01-01T01:00:00Z", "BALCAO", "5.00"),
                pedido("2026-03-10T15:00:00Z", "BALCAO", "7.50"),
                // Fora da janela.
                pedido("2025-02-10T15:00:00Z", "BALCAO", "99.00"));

        List<ResumoCliente.Mes> meses = PadraoDeCompra.comprasPorMes(pedidos, LocalDate.parse("2026-03-20"));

        assertThat(meses).hasSize(12);
        assertThat(meses.get(0).mes()).isEqualTo("2025-04");
        assertThat(meses.get(11).mes()).isEqualTo("2026-03");
        assertThat(meses).filteredOn(m -> m.mes().equals("2025-12")).singleElement()
                .satisfies(m -> assertThat(m.total()).isEqualByComparingTo("5.00"));
        assertThat(meses).filteredOn(m -> m.mes().equals("2026-01")).singleElement()
                .satisfies(m -> assertThat(m.pedidos()).isEqualTo(1));
        assertThat(meses).filteredOn(m -> m.mes().equals("2025-05")).singleElement()
                .satisfies(m -> {
                    assertThat(m.pedidos()).isZero();
                    assertThat(m.total()).isEqualByComparingTo("0");
                });
    }

    @Test
    void padrao_nuloComMenosDeTresPedidos() {
        List<Pedido> dois = List.of(pedido("2026-01-15T15:00:00Z", "BALCAO", "1"),
                pedido("2026-01-16T15:00:00Z", "BALCAO", "1"));

        assertThat(PadraoDeCompra.diaSemana(dois)).isNull();
        assertThat(PadraoDeCompra.faixaHoraria(dois)).isNull();
    }

    @Test
    void diaSemana_noFusoDaLoja_eEmpatePeloMaisRecente() {
        // Sábado 17/01/2026 às 01h UTC = sexta 16/01 às 22h na loja.
        List<Pedido> pedidos = List.of(
                pedido("2026-01-17T01:00:00Z", "MESA", "1"),
                pedido("2026-01-24T01:00:00Z", "MESA", "1"),
                pedido("2026-01-12T15:00:00Z", "BALCAO", "1"),
                pedido("2026-01-26T15:00:00Z", "BALCAO", "1"));

        // Duas sextas e duas segundas; a segunda é a mais recente.
        assertThat(PadraoDeCompra.diaSemana(pedidos)).isEqualTo(new ResumoCliente.DiaSemana(1, 2));
        assertThat(PadraoDeCompra.diaSemana(pedidos.subList(0, 3))).isEqualTo(new ResumoCliente.DiaSemana(5, 2));
    }

    @Test
    void faixaHoraria_atravessaAMeiaNoite() {
        // 23h, 00h e 01h na loja.
        List<Pedido> pedidos = List.of(
                pedido("2026-01-11T02:00:00Z", "MESA", "1"),
                pedido("2026-01-12T03:30:00Z", "MESA", "1"),
                pedido("2026-01-13T04:10:00Z", "MESA", "1"),
                pedido("2026-01-13T15:00:00Z", "BALCAO", "1"));

        assertThat(PadraoDeCompra.faixaHoraria(pedidos)).isEqualTo(new ResumoCliente.FaixaHoraria(23, 2, 3));
    }

    @Test
    void canais_porPedidos() {
        List<Pedido> pedidos = List.of(pedido("2026-01-11T15:00:00Z", "MARKETPLACE", "10"),
                pedido("2026-01-12T15:00:00Z", "BALCAO", "5"), pedido("2026-01-13T15:00:00Z", "BALCAO", "5"));

        assertThat(PadraoDeCompra.canais(pedidos)).containsExactly(
                new ResumoCliente.Canal("BALCAO", 2, new BigDecimal("10.00")),
                new ResumoCliente.Canal("MARKETPLACE", 1, new BigDecimal("10.00")));
    }

    @Test
    void tops_cincoNoMaximo_porTotal_eSessaoComFaixa() {
        List<Item> itens = new ArrayList<>();
        for (int i = 1; i <= 7; i++) {
            itens.add(item("SKU-" + i, "Produto " + i, 1L, "Essências", "1.000", i + "0.00"));
        }
        itens.add(new Item("SESS-3", "SESS-3", null, null, "Premium", null, null, null, null, new BigDecimal("2"),
                new BigDecimal("100.00"), Instant.parse("2026-01-01T00:00:00Z")));

        List<ResumoCliente.TopProduto> top = PadraoDeCompra.topProdutos(itens);

        assertThat(top).hasSize(5);
        assertThat(top.get(0)).satisfies(t -> {
            assertThat(t.sku()).isEqualTo("SESS-3");
            assertThat(t.tipo()).isEqualTo("SESSAO");
            assertThat(t.nome()).isEqualTo("Sessão de narguilé · Premium");
        });
        assertThat(top.get(1).sku()).isEqualTo("SKU-7");
        assertThat(top.get(1).quantidade().toPlainString()).isEqualTo("1");

        List<ResumoCliente.TopGrupo> categorias = PadraoDeCompra.topCategorias(itens);
        assertThat(categorias).singleElement().satisfies(c -> {
            assertThat(c.quantidade().toPlainString()).isEqualTo("7");
            assertThat(c.total()).isEqualByComparingTo("280.00");
        });
        assertThat(PadraoDeCompra.topMarcas(itens)).isEmpty();
    }

    @Test
    void quantidade_semZerosNemNotacaoCientifica() {
        assertThat(PadraoDeCompra.quantidade(new BigDecimal("10.000")).toString()).isEqualTo("10");
        assertThat(PadraoDeCompra.quantidade(new BigDecimal("0.500")).toString()).isEqualTo("0.5");
    }

    private static Item item(String sku, String nome, Long categoria, String categoriaNome, String quantidade,
            String total) {
        return new Item(sku, nome, nome, null, null, categoria, categoriaNome, null, null, new BigDecimal(quantidade),
                new BigDecimal(total), Instant.parse("2026-01-01T00:00:00Z"));
    }
}
