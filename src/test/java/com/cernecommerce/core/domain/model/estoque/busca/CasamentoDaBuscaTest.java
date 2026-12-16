package com.cernecommerce.core.domain.model.estoque.busca;

import com.cernecommerce.core.domain.model.estoque.busca.CasamentoDaBusca.Variacao;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Termos casados e variação casada (PROMPT_BACKEND_BUSCA_PRODUTOS §3.4). */
class CasamentoDaBuscaTest {

    private static Variacao v(String sku, String barcode, boolean ativa, String estoque, String... valores) {
        return new Variacao(sku, barcode, ativa, new BigDecimal(estoque), List.of(valores));
    }

    @Test
    void termosCasados_palavraERaizQueAparecem() {
        assertThat(CasamentoDaBusca.termosCasados("Essências LARANJA", "luky essencia laranja 50 g 50g"))
                .containsExactly("essencia", "laranja");
        assertThat(CasamentoDaBusca.termosCasados("sedas", "seda sedas king size")).containsExactly("sedas", "seda");
    }

    @Test
    void termosCasados_naAproximada_vemAPalavraDoDocumento() {
        assertThat(CasamentoDaBusca.termosCasados("piteira gorrila", "pit-01 piteira murano gorila"))
                .containsExactly("piteira", "gorila");
        // Curta demais para aproximar, e nada parecido: fica de fora.
        assertThat(CasamentoDaBusca.termosCasados("uva zzzzzz", "piteira murano")).isEmpty();
    }

    @Test
    void variacaoCasada_peloCodigoDaVariacao_mesmoComNota6() {
        List<Variacao> vs = List.of(v("LUKY-UVA", "7890000000010", true, "3", "Uva"),
                v("LUKY-LAR", "7890000000027", true, "9", "Laranja", "50 g"));

        assertThat(CasamentoDaBusca.variacaoCasada("7890000000027", 6, vs))
                .isEqualTo(new BuscaDoItem.VariacaoCasada("LUKY-LAR", "Laranja · 50 g", new BigDecimal("9")));
        assertThat(CasamentoDaBusca.variacaoCasada("luky-uva", 6, vs).sku()).isEqualTo("LUKY-UVA");
    }

    @Test
    void variacaoCasada_nulaQuandoONomeTemTodasAsPalavras_ouCodigoDoProprioProduto() {
        List<Variacao> vs = List.of(v("ZIGY-LAR", null, true, "1", "Laranja"));
        assertThat(CasamentoDaBusca.variacaoCasada("laranja", 3, vs)).isNull();
        assertThat(CasamentoDaBusca.variacaoCasada("laranja", 5, vs)).isNull();
        assertThat(CasamentoDaBusca.variacaoCasada("ZIGY", 6, vs)).isNull();
    }

    @Test
    void variacaoCasada_aQueCasaMaisPalavras_noEmpateAAtivaComMaisEstoque() {
        List<Variacao> vs = List.of(
                v("LUKY-LAR-25", null, true, "2", "Laranja", "25 g"),
                v("LUKY-LAR-50", null, true, "9", "Laranja", "50 g"),
                v("LUKY-LAR-OFF", null, false, "99", "Laranja", "50 g"),
                v("LUKY-UVA", null, true, "50", "Uva", "50 g"));

        assertThat(CasamentoDaBusca.variacaoCasada("laranja 50g", 2, vs).sku()).isEqualTo("LUKY-LAR-50");
        assertThat(CasamentoDaBusca.variacaoCasada("laranja", 2, vs).sku()).isEqualTo("LUKY-LAR-50");
        assertThat(CasamentoDaBusca.variacaoCasada("menta", 2, vs)).isNull();
    }

    @Test
    void rotulo_semOHexDaCor() {
        List<Variacao> vs = List.of(v("PIT-PRE", null, true, "1", "Preta #000000"));
        assertThat(CasamentoDaBusca.variacaoCasada("preta", 2, vs).rotulo()).isEqualTo("Preta");
    }

    @Test
    void temPalavraParaAproximar_soComQuatroLetrasOuMais() {
        assertThat(CasamentoDaBusca.temPalavraParaAproximar("uva 50g")).isFalse();
        assertThat(CasamentoDaBusca.temPalavraParaAproximar("uva gorrila")).isTrue();
    }

    // Fatia D: sinônimos.

    @Test
    void termosCasados_comSinonimo_trazAPalavraDigitadaEAExpansao() {
        Sinonimos s = new Sinonimos(java.util.Map.of("narga", List.of("narguile")));
        assertThat(CasamentoDaBusca.termosCasados("narga aladin", "narg-01 narguile aladin", s))
                .containsExactly("narga", "narguile", "aladin");
        assertThat(CasamentoDaBusca.termosCasados("nargas", "narg-01 narguile aladin", s))
                .containsExactly("nargas", "narguile");
        // Sem sinônimo, o mesmo de antes.
        assertThat(CasamentoDaBusca.termosCasados("sedas", "seda sedas king size", Sinonimos.NENHUM))
                .containsExactly("sedas", "seda");
    }

    @Test
    void variacaoCasada_contaAPalavraQueCasaPeloSinonimo() {
        Sinonimos s = new Sinonimos(java.util.Map.of("tangerina", List.of("laranja")));
        List<CasamentoDaBusca.Variacao> vs = List.of(
                new CasamentoDaBusca.Variacao("LUKY-UVA", null, true, BigDecimal.ONE, List.of("Uva")),
                new CasamentoDaBusca.Variacao("LUKY-LAR", null, true, BigDecimal.ONE, List.of("Laranja")));
        assertThat(CasamentoDaBusca.variacaoCasada("tangerina", 2, vs)).isNull();
        assertThat(CasamentoDaBusca.variacaoCasada("tangerina", 2, vs, s).sku()).isEqualTo("LUKY-LAR");
    }
}
