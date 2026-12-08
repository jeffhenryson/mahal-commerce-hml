package com.cernecommerce.core.domain.model.pedido;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class TopProductTest {

    @Test
    void kind_saiDoPrefixoDoSku() {
        assertThat(OrderSummary.TopProduct.Kind.of("SESS-2")).isEqualTo(OrderSummary.TopProduct.Kind.SESSAO);
        assertThat(OrderSummary.TopProduct.Kind.of("SESS-PESSOAL")).isEqualTo(OrderSummary.TopProduct.Kind.SESSAO);
        assertThat(OrderSummary.TopProduct.Kind.of("ADIC-4")).isEqualTo(OrderSummary.TopProduct.Kind.ADICIONAL);
        assertThat(OrderSummary.TopProduct.Kind.of("CARV-001")).isEqualTo(OrderSummary.TopProduct.Kind.PRODUTO);
        assertThat(new OrderSummary.TopProduct("SESS-2", "x", BigDecimal.ONE, BigDecimal.ONE).kind())
                .isEqualTo(OrderSummary.TopProduct.Kind.SESSAO);
    }

    @Test
    void sessao_nuncaMostraOCodigo() {
        assertThat(OrderSummary.TopProduct.nomeLegivel("SESS-2", null, "Sessão Premium + vaso grande + gelo"))
                .isEqualTo("Sessão de narguilé · Premium");
        assertThat(OrderSummary.TopProduct.nomeLegivel("SESS-PESSOAL", null, "Sessão (itens pessoais)"))
                .isEqualTo("Sessão de narguilé · itens pessoais");
        assertThat(OrderSummary.TopProduct.nomeLegivel("SESS-3", null, "Sessão Tradicional (compra de essência)"))
                .isEqualTo("Sessão de narguilé · Tradicional");
        assertThat(OrderSummary.TopProduct.nomeLegivel("SESS-2", null, null)).isEqualTo("Sessão de narguilé");
        // Item antigo que congelou o próprio SKU como nome: o código não vaza.
        assertThat(OrderSummary.TopProduct.nomeLegivel("SESS-2", null, "SESS-2")).isEqualTo("Sessão de narguilé");
        assertThat(OrderSummary.TopProduct.nomeLegivel("ADIC-4", null, "ADIC-4")).isEqualTo("Adicional de sessão");
    }

    @Test
    void produto_usaCatalogoDepoisItemDepoisSku() {
        assertThat(OrderSummary.TopProduct.nomeLegivel("CARV-001", "Carvão em Barra", "Carvão antigo"))
                .isEqualTo("Carvão em Barra");
        assertThat(OrderSummary.TopProduct.nomeLegivel("CARV-001", null, "Carvão antigo")).isEqualTo("Carvão antigo");
        assertThat(OrderSummary.TopProduct.nomeLegivel("CARV-001", null, null)).isEqualTo("CARV-001");
    }

    @Test
    void adicional_usaONomeCongelado() {
        assertThat(OrderSummary.TopProduct.nomeLegivel("ADIC-4", null, "Vaso grande")).isEqualTo("Vaso grande");
        assertThat(OrderSummary.TopProduct.nomeLegivel("ADIC-4", null, null)).isEqualTo("Adicional de sessão");
    }
}
