package com.cernecommerce.core.domain.model.estoque.busca;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

/** Quais buscas viram registro (PROMPT_BACKEND_BUSCA_PRODUTOS §6.1, fatia E). */
class EventoBuscaTest {

    private static final Instant AGORA = Instant.parse("2026-12-15T12:00:00Z");

    private static boolean registra(String termo) {
        return EventoBusca.registravel(termo, TelaBusca.PDV, TipoEventoBusca.SEM_RESULTADO, 0, null, 7L, AGORA)
                .isPresent();
    }

    @Test
    void normaliza_eGuardaADigitada() {
        EventoBusca e = EventoBusca.registravel("  Piteira GORRILA ", TelaBusca.CATALOGO,
                TipoEventoBusca.APROXIMADA_CLICADA, 1, " PIT-01 ", 7L, AGORA).orElseThrow();
        assertThat(e.termo()).isEqualTo("Piteira GORRILA");
        assertThat(e.termoNorm()).isEqualTo("piteira gorrila");
        assertThat(e.skuClicado()).isEqualTo("PIT-01");
        assertThat(e.resultados()).isEqualTo(1);
        assertThat(e.usuarioId()).isEqualTo(7L);
        assertThat(e.criadoEm()).isEqualTo(AGORA);
    }

    @Test
    void termoCurtoOuVazio_naoRegistra() {
        assertThat(registra(null)).isFalse();
        assertThat(registra("  ")).isFalse();
        assertThat(registra("a")).isFalse();
        assertThat(registra("ab")).isTrue();
    }

    @Test
    void caraDeTelefoneOuCpf_naoRegistra() {
        assertThat(registra("11987654321")).isFalse();
        assertThat(registra("1132654321")).isFalse();
        assertThat(registra("(11) 98765-4321")).isFalse();
        assertThat(registra("123.456.789-01")).isFalse();
        // EAN (13 dígitos), código curto e termo com letra continuam valendo.
        assertThat(registra("7890000000010")).isTrue();
        assertThat(registra("123456")).isTrue();
        assertThat(registra("seda 11987654321")).isTrue();
    }

    @Test
    void longoDemais_cortaEmVezDeRecusar_eResultadosNegativosViramZero() {
        EventoBusca e = EventoBusca.registravel("x".repeat(150), TelaBusca.PDV, TipoEventoBusca.SEM_RESULTADO, -3,
                "S".repeat(80), null, AGORA).orElseThrow();
        assertThat(e.termo()).hasSize(100);
        assertThat(e.termoNorm()).hasSize(100);
        assertThat(e.skuClicado()).hasSize(50);
        assertThat(e.resultados()).isZero();
        assertThat(EventoBusca.registravel("uva", TelaBusca.PDV, TipoEventoBusca.SEM_RESULTADO, null, " ", null,
                AGORA).orElseThrow().skuClicado()).isNull();
    }
}
