package com.cernecommerce.core.domain.model.estoque.contagem;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** §2.6: a diferença que a revisão mostra é a que a aprovação lança. */
class DiferencaItemTest {

    private static final Instant T = Instant.parse("2026-12-09T15:00:00Z");

    private static ItemContagem contado(TipoItemContagem kind, ValoresContados v, EsperadoNoMomento e) {
        return ItemContagem.pendente("X", kind, 1L, "k").registrar(v, e, false, "ana", T).item();
    }

    @Test
    void naoContado_semDiferenca() {
        assertThat(DiferencaItem.de(ItemContagem.pendente("X", TipoItemContagem.UNIDADES, 1L, "k"), null)
                .temDiferenca()).isFalse();
    }

    @Test
    void unidades_contadoMenosEsperado_eSobraTemFlag() {
        DiferencaItem falta = DiferencaItem.de(contado(TipoItemContagem.UNIDADES,
                ValoresContados.unidades(new BigDecimal("7")), EsperadoNoMomento.unidades(BigDecimal.TEN)), null);
        assertThat(falta.diffUnits()).isEqualByComparingTo("-3");
        assertThat(falta.flags()).isEmpty();

        DiferencaItem sobra = DiferencaItem.de(contado(TipoItemContagem.UNIDADES,
                ValoresContados.unidades(new BigDecimal("12")), EsperadoNoMomento.unidades(BigDecimal.TEN)), null);
        assertThat(sobra.flags()).containsExactly(FlagRevisao.SOBRA);
    }

    @Test
    void caixas_umaFechadaAMenos_eAMaisRecente_eAFlagAparece() {
        // QA 4: esperado 12 + 8 fechadas (12 a mais antiga) e 8 soltas = 28; contou 1 fechada e as 8 soltas.
        EsperadoNoMomento e = EsperadoNoMomento.comCaixas(new BigDecimal("28"), List.of(12, 8));
        DiferencaItem d = DiferencaItem.de(contado(TipoItemContagem.CAIXAS,
                ValoresContados.caixas(1, new BigDecimal("8"), List.of()), e), null);
        assertThat(d.caixasFaltando()).isEqualTo(1);
        assertThat(d.diffUnits()).isEqualByComparingTo("-8");
        assertThat(d.flags()).containsExactly(FlagRevisao.CAIXA_FECHADA_FALTANDO);
    }

    @Test
    void caixas_aMais_valemAMediana_eSemFechadaParaMedir_usamOTamanhoInformado() {
        DiferencaItem comMediana = DiferencaItem.de(contado(TipoItemContagem.CAIXAS,
                ValoresContados.caixas(3, new BigDecimal("2"), List.of()),
                EsperadoNoMomento.comCaixas(new BigDecimal("26"), List.of(12, 12))), 50);
        assertThat(comMediana.caixasSobrando()).isEqualTo(1);
        assertThat(comMediana.unidadesPorCaixaExtra()).isEqualTo(12);
        assertThat(comMediana.diffUnits()).isEqualByComparingTo("12");

        DiferencaItem semFechada = DiferencaItem.de(contado(TipoItemContagem.CAIXAS,
                ValoresContados.caixas(1, new BigDecimal("2"), List.of()),
                EsperadoNoMomento.comCaixas(new BigDecimal("2"), List.of())), 10);
        assertThat(semFechada.unidadesPorCaixaExtra()).isEqualTo(10);
        assertThat(semFechada.diffUnits()).isEqualByComparingTo("10");

        DiferencaItem semTamanho = DiferencaItem.de(contado(TipoItemContagem.CAIXAS,
                ValoresContados.caixas(1, new BigDecimal("2"), List.of()),
                EsperadoNoMomento.comCaixas(new BigDecimal("2"), List.of())), null);
        assertThat(semTamanho.diffUnits()).isEqualByComparingTo("0");
        assertThat(semTamanho.temDiferenca()).isTrue();
    }

    @Test
    void caixas_soltasAbaixo() {
        DiferencaItem d = DiferencaItem.de(contado(TipoItemContagem.CAIXAS,
                ValoresContados.caixas(1, new BigDecimal("3"), List.of()),
                EsperadoNoMomento.comCaixas(new BigDecimal("17"), List.of(12))), null);
        assertThat(d.diffSoltas()).isEqualByComparingTo("-2");
        assertThat(d.flags()).containsExactly(FlagRevisao.SOLTAS_ABAIXO);
    }

    @Test
    void cigarro_porNivel_eTotalEmUnidades() {
        CigarroDoItem niveis = CigarroDoItem.niveis(Map.of(NivelCigarro.MACO, "M", NivelCigarro.UNIDADE, "U"),
                Map.of(NivelCigarro.MACO, 20, NivelCigarro.UNIDADE, 1));
        ItemContagem item = ItemContagem.pendenteCigarro("U", niveis, 1L, "k").registrar(
                ValoresContados.cigarro(Map.of("MACO", 2, "UNIDADE", 15)),
                EsperadoNoMomento.cigarro(niveis, Map.of(NivelCigarro.MACO, new BigDecimal("3"),
                        NivelCigarro.UNIDADE, new BigDecimal("5"))), false, "ana", T).item();
        DiferencaItem d = DiferencaItem.de(item, null);
        assertThat(d.porNivel().get(NivelCigarro.MACO)).isEqualByComparingTo("-1");
        assertThat(d.porNivel().get(NivelCigarro.UNIDADE)).isEqualByComparingTo("10");
        assertThat(d.diffUnits()).isEqualByComparingTo("-10");
    }

    @Test
    void emReais_usaOPrecoDeCadaSku_eSemPrecoValeZero() {
        DiferencaItem d = DiferencaItem.de(contado(TipoItemContagem.UNIDADES,
                ValoresContados.unidades(new BigDecimal("7")), EsperadoNoMomento.unidades(BigDecimal.TEN)), null);
        ItemContagem item = ItemContagem.pendente("X", TipoItemContagem.UNIDADES, 1L, "k");
        assertThat(d.emReais(item, Map.of("X", new BigDecimal("2.50"))::get)).isEqualByComparingTo("-7.50");
        assertThat(d.emReais(item, sku -> null)).isEqualByComparingTo("0");
    }

    @Test
    void faltaSemPreco_nuloOuZero_soQuandoFalta() {
        ItemContagem item = ItemContagem.pendente("X", TipoItemContagem.UNIDADES, 1L, "k");
        DiferencaItem falta = DiferencaItem.de(contado(TipoItemContagem.UNIDADES,
                ValoresContados.unidades(new BigDecimal("7")), EsperadoNoMomento.unidades(BigDecimal.TEN)), null);
        assertThat(falta.faltaSemPreco(item, sku -> null)).isTrue();
        assertThat(falta.faltaSemPreco(item, sku -> BigDecimal.ZERO)).isTrue();
        assertThat(falta.faltaSemPreco(item, sku -> BigDecimal.ONE)).isFalse();

        DiferencaItem sobra = DiferencaItem.de(contado(TipoItemContagem.UNIDADES,
                ValoresContados.unidades(new BigDecimal("12")), EsperadoNoMomento.unidades(BigDecimal.TEN)), null);
        assertThat(sobra.faltaSemPreco(item, sku -> null)).isFalse();
    }
}
