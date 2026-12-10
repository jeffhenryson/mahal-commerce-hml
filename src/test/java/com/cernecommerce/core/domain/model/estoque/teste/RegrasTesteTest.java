package com.cernecommerce.core.domain.model.estoque.teste;

import com.cernecommerce.core.domain.exception.estoque.InvalidProdutoTesteException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RegrasTesteTest {

    private static TesteMetricas comRitmo(String ritmo, String custoMedio) {
        return new TesteMetricas(BigDecimal.TEN, BigDecimal.ONE, BigDecimal.ONE, BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.TEN, null, null, null, null, null, null, null, null, null, new BigDecimal(ritmo), null,
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, null, null,
                custoMedio == null ? null : new BigDecimal(custoMedio), null);
    }

    @Test
    void sugestoes_minimoRecompraELiquidacao() {
        // Ritmo 3,5/semana: mínimo ceil(3,5 × 2) = 7; recompra ceil(3,5 × 4 − 4) = 10; liquidação 8 / 0,8 = 10.
        RegrasTeste.Sugestoes s = RegrasTeste.sugestoes(comRitmo("3.5", "8.00"), EstoqueConfig.PADRAO,
                new BigDecimal("4"), new BigDecimal("20"));

        assertThat(s.estoqueMinimo()).isEqualByComparingTo("7");
        assertThat(s.recompraQtd()).isEqualByComparingTo("10");
        assertThat(s.precoLiquidacao()).isEqualByComparingTo("10.00");
    }

    @Test
    void sugestoes_semVenda_minimoUm_recompraZero_semCustoSemLiquidacao() {
        RegrasTeste.Sugestoes s = RegrasTeste.sugestoes(comRitmo("0", null), EstoqueConfig.PADRAO,
                new BigDecimal("4"), new BigDecimal("20"));

        assertThat(s.estoqueMinimo()).isEqualByComparingTo("1");
        assertThat(s.recompraQtd()).isEqualByComparingTo("0");
        assertThat(s.precoLiquidacao()).isNull();
    }

    @Test
    void config_validacao() {
        assertThat(EstoqueConfig.PADRAO.validar()).isEqualTo(EstoqueConfig.PADRAO);
        assertThatThrownBy(() -> new EstoqueConfig(30, 20, 20, 2, 4).validar())
                .isInstanceOf(InvalidProdutoTesteException.class).hasMessageContaining("testeReprovarPercent");
        assertThatThrownBy(() -> new EstoqueConfig(0, 60, 20, 2, 4).validar())
                .isInstanceOf(InvalidProdutoTesteException.class);
        assertThatThrownBy(() -> new EstoqueConfig(30, 101, 20, 2, 4).validar())
                .isInstanceOf(InvalidProdutoTesteException.class);
        assertThatThrownBy(() -> new EstoqueConfig(30, 60, 20, 0, 4).validar())
                .isInstanceOf(InvalidProdutoTesteException.class);
    }
}
