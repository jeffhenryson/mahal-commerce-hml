package com.cernecommerce.core.domain.model.estoque.teste;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;

class ProdutoTesteTest {

    private static final ZoneId SP = ZoneId.of("America/Sao_Paulo");
    private static final Instant INICIO = LocalDateTime.of(2026, 11, 26, 14, 0).atZone(SP).toInstant();

    private static TesteMetricas metricas() {
        return new TesteMetricas(BigDecimal.TEN, BigDecimal.ONE, BigDecimal.valueOf(9), BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.TEN, null, null, null, null, null, null, null, null, null,
                BigDecimal.ONE, null, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, null, null, null, null);
    }

    @Test
    void abrir_fimPrevistoEInicioMaisPrazo_eVenceNoComecoDoDia() {
        ProdutoTeste t = ProdutoTeste.abrir(1L, "ESS", INICIO, 30, SP, INICIO);

        assertThat(t.fimPrevistoEm()).isEqualTo(LocalDate.of(2026, 12, 26));
        assertThat(t.prazoVencido(LocalDate.of(2026, 12, 25))).isFalse();
        assertThat(t.prazoVencido(LocalDate.of(2026, 12, 26))).isTrue();
        assertThat(t.diaAtual(LocalDate.of(2026, 11, 26), SP)).isEqualTo(1);
        assertThat(t.diaAtual(LocalDate.of(2026, 12, 7), SP)).isEqualTo(12);
        assertThat(t.diaAtual(LocalDate.of(2027, 1, 30), SP)).as("nunca passa do prazo").isEqualTo(30);
    }

    @Test
    void paraDecidir_congelaEFechaOLote_eDiaAtualParaNoDiaDoCongelamento() {
        Instant congelou = LocalDateTime.of(2026, 12, 4, 20, 0).atZone(SP).toInstant();
        ProdutoTeste t = ProdutoTeste.abrir(1L, "ESS", INICIO, 30, SP, INICIO)
                .paraDecidir(congelou, metricas(), TesteVeredito.REPROVADO);

        assertThat(t.status()).isEqualTo(TesteStatus.PARA_DECIDIR);
        assertThat(t.loteFechadoEm()).isEqualTo(congelou);
        assertThat(t.congeladoEm()).isEqualTo(congelou);
        assertThat(t.quantidadeLote()).isEqualByComparingTo("10");
        assertThat(t.diaAtual(LocalDate.of(2026, 12, 20), SP)).isEqualTo(9);
    }

    @Test
    void observar_estendeOPrazo_mantemOLoteOriginal_eVoltaParaEmTeste() {
        Instant congelou = LocalDateTime.of(2026, 12, 26, 0, 10).atZone(SP).toInstant();
        ProdutoTeste t = ProdutoTeste.abrir(1L, "ESS", INICIO, 30, SP, INICIO)
                .paraDecidir(congelou, metricas(), TesteVeredito.OBSERVAR)
                .observar(15, congelou.plusSeconds(3600), SP);

        assertThat(t.status()).isEqualTo(TesteStatus.EM_TESTE);
        assertThat(t.estendidoDias()).isEqualTo(15);
        assertThat(t.prazoTotal()).isEqualTo(45);
        assertThat(t.fimPrevistoEm()).isEqualTo(LocalDate.of(2027, 1, 10));
        assertThat(t.loteFechadoEm()).as("o lote continua o original").isEqualTo(congelou);
        assertThat(t.congeladoEm()).isNull();
        assertThat(t.metricasSnapshot()).isNull();

        Instant deNovo = congelou.plusSeconds(15L * 86_400);
        ProdutoTeste segunda = t.paraDecidir(deNovo, metricas(), TesteVeredito.APROVADO);
        assertThat(segunda.loteFechadoEm()).as("o segundo congelamento não mexe no lote").isEqualTo(congelou);
        assertThat(segunda.congeladoEm()).isEqualTo(deNovo);
    }

    @Test
    void encerrar_reprovadoComDesativarAoZerar_ficaPendente() {
        Instant agora = INICIO.plusSeconds(40L * 86_400);
        ProdutoTeste t = ProdutoTeste.abrir(1L, "ESS", INICIO, 30, SP, INICIO)
                .encerrar(TesteVeredito.REPROVADO, AcaoReprovado.DESATIVAR_AO_ZERAR, "dono", agora, "não vendeu",
                        metricas(), TesteVeredito.REPROVADO);

        assertThat(t.status()).isEqualTo(TesteStatus.ENCERRADO);
        assertThat(t.desativarAoZerarPendente()).isTrue();
        assertThat(t.decididoPor()).isEqualTo("dono");
        assertThat(t.metricasSnapshot()).isNotNull();
        assertThat(t.desativado().desativarAoZerarPendente()).isFalse();
    }

    @Test
    void reprogramar_semObservar_reabreALoteEMantemOEstendido() {
        Instant novoInicio = INICIO.minusSeconds(5L * 86_400);
        ProdutoTeste t = ProdutoTeste.abrir(1L, "ESS", INICIO, 30, SP, INICIO)
                .paraDecidir(INICIO.plusSeconds(86_400), metricas(), TesteVeredito.APROVADO)
                .reprogramar(novoInicio, 60, SP);

        assertThat(t.status()).isEqualTo(TesteStatus.EM_TESTE);
        assertThat(t.inicioEm()).isEqualTo(novoInicio);
        assertThat(t.prazoDias()).isEqualTo(60);
        assertThat(t.loteFechadoEm()).isNull();
        assertThat(t.fimPrevistoEm()).isEqualTo(LocalDate.of(2027, 1, 20));
    }
}
