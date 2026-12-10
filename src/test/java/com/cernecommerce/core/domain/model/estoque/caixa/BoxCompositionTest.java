package com.cernecommerce.core.domain.model.estoque.caixa;

import com.cernecommerce.core.domain.exception.estoque.BoxCompositionMismatchException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BoxCompositionTest {

    @Test
    void totalEhCaixasMaisSoltas() {
        BoxComposition c = new BoxComposition(List.of(12, 12, 8), new BigDecimal("2"));
        assertThat(c.total()).isEqualByComparingTo("34");
        c.exigirTotal(new BigDecimal("34"));
    }

    @Test
    void soltasNulasValemZero() {
        BoxComposition c = new BoxComposition(List.of(12), null);
        assertThat(c.loose()).isEqualByComparingTo("0");
        assertThat(c.total()).isEqualByComparingTo("12");
    }

    @Test
    void totalDiferenteDaQuantidade_400() {
        BoxComposition c = new BoxComposition(List.of(12, 12, 8), BigDecimal.ZERO);
        assertThatThrownBy(() -> c.exigirTotal(new BigDecimal("30")))
                .isInstanceOf(BoxCompositionMismatchException.class)
                .hasMessageContaining("32")
                .hasMessageContaining("30");
    }

    @Test
    void caixaComMenosDeUmaUnidade_ouSoltasNegativas_400() {
        assertThatThrownBy(() -> new BoxComposition(List.of(12, 0), BigDecimal.ZERO))
                .isInstanceOf(BoxCompositionMismatchException.class);
        assertThatThrownBy(() -> new BoxComposition(List.of(12), new BigDecimal("-1")))
                .isInstanceOf(BoxCompositionMismatchException.class);
        assertThatThrownBy(() -> new BoxComposition(null, BigDecimal.ZERO))
                .isInstanceOf(BoxCompositionMismatchException.class);
    }
}
