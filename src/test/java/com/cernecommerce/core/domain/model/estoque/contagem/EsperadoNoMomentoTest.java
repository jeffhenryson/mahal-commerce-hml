package com.cernecommerce.core.domain.model.estoque.contagem;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class EsperadoNoMomentoTest {

    @Test
    void soltasSaoOTotalMenosAsFechadas() {
        // saldo 31: fechadas 12 e 8 (20), aberta com 11 → soltas 11
        EsperadoNoMomento e = EsperadoNoMomento.comCaixas(new BigDecimal("31"), List.of(12, 8));
        assertThat(e.fechadas()).isEqualTo(2);
        assertThat(e.soltas()).isEqualByComparingTo("11");
    }

    @Test
    void unidadesDeNCaixas_somaAsMaisAntigas_eAsExtrasValemAMediana() {
        EsperadoNoMomento e = EsperadoNoMomento.comCaixas(new BigDecimal("32"), List.of(12, 12, 8));
        assertThat(e.unidadesDe(1)).isEqualTo(12);
        assertThat(e.unidadesDe(3)).isEqualTo(32);
        assertThat(e.unidadesDe(4)).isEqualTo(44); // a quarta vale a mediana (12)
        assertThat(e.unidadesDe(0)).isZero();
    }

    @Test
    void semCaixasFechadas_extraNaoTemTamanho_valeZero() {
        EsperadoNoMomento e = EsperadoNoMomento.comCaixas(new BigDecimal("5"), List.of());
        assertThat(e.unidadesDe(2)).isZero();
        assertThat(e.soltas()).isEqualByComparingTo("5");
    }

    @Test
    void semCaixas_soOTotal() {
        EsperadoNoMomento e = EsperadoNoMomento.unidades(new BigDecimal("7"));
        assertThat(e.total()).isEqualByComparingTo("7");
        assertThat(e.fechadas()).isZero();
    }
}
