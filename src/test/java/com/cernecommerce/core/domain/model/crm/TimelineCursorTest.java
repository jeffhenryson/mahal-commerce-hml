package com.cernecommerce.core.domain.model.crm;

import com.cernecommerce.core.domain.exception.crm.InvalidCustomerFilterException;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TimelineCursorTest {

    @Test
    void idaEVolta_comMicrossegundosEChaveNegativa() {
        TimelineCursor c = new TimelineCursor(Instant.parse("2026-12-11T21:10:00.123456Z"),
                EventoTimeline.Tipo.ATENCAO, -42);

        assertThat(TimelineCursor.decodificar(c.codificar())).isEqualTo(c);
    }

    @Test
    void vazioEhDoComeco() {
        assertThat(TimelineCursor.decodificar(null)).isNull();
        assertThat(TimelineCursor.decodificar(" ")).isNull();
    }

    @Test
    void lixo_invalidFilterNoCursor() {
        String tipoErrado = Base64.getUrlEncoder().encodeToString("2026-12-11T21:10:00Z|XPTO|1".getBytes());
        for (String lixo : new String[] {"lixo!", "abc", tipoErrado}) {
            assertThatThrownBy(() -> TimelineCursor.decodificar(lixo))
                    .isInstanceOfSatisfying(InvalidCustomerFilterException.class,
                            e -> assertThat(e.param()).isEqualTo("cursor"));
        }
    }
}
