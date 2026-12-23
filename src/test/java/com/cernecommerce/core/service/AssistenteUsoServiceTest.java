package com.cernecommerce.core.service;

import com.cernecommerce.core.domain.exception.assistente.AssistenteLimiteMensalException;
import com.cernecommerce.core.domain.model.assistente.PrecoTokens;
import com.cernecommerce.core.domain.model.assistente.RegistroUso;
import com.cernecommerce.core.domain.model.assistente.UsoConversa;
import com.cernecommerce.core.domain.model.assistente.UsoMensal;
import com.cernecommerce.core.domain.model.assistente.UsoProprio;
import com.cernecommerce.core.domain.model.assistente.UsoTokens;
import com.cernecommerce.core.ports.in.AssistantIntegrationUseCase;
import com.cernecommerce.core.ports.out.assistente.AssistenteUsoPort;
import com.cernecommerce.core.ports.out.assistente.AssistenteUsoPort.UsoAgrupado;
import com.cernecommerce.core.ports.out.assistente.AssistenteUsoPort.UsoTurno;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AssistenteUsoServiceTest {

    private static final Instant AGORA = Instant.parse("2026-12-21T15:00:00Z");
    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

    /** Sonnet pelo provedor; Haiku pelo modelo (mais barato); escrita no cache com preço próprio. */
    private static final PrecoTokens SONNET = new PrecoTokens(new BigDecimal("2"), new BigDecimal("10"),
            new BigDecimal("0.10"), new BigDecimal("4"));
    private static final PrecoTokens HAIKU = new PrecoTokens(new BigDecimal("0.10"), new BigDecimal("0.50"),
            new BigDecimal("0.01"), new BigDecimal("0.20"));

    private final AssistenteUsoPort port = mock(AssistenteUsoPort.class);
    private final AssistantIntegrationUseCase integracao = mock(AssistantIntegrationUseCase.class);
    private final AssistenteUsoService service = new AssistenteUsoService(port, integracao,
            Map.of("ANTHROPIC", SONNET),
            modelo -> "claude-haiku-5-5".equals(modelo) ? Optional.of(HAIKU) : Optional.empty(),
            "USD", Clock.fixed(AGORA, ZoneOffset.UTC), FUSO);

    @Test
    void registra_turno_com_gasto_e_ignora_turno_sem_token() {
        RegistroUso comGasto = new RegistroUso("c1", null, "ana", "ANTHROPIC", "m", new UsoTokens(1, 0, 0));
        service.registrar(comGasto);
        service.registrar(new RegistroUso("c1", "m1", "ana", "ANTHROPIC", "m", UsoTokens.ZERO));

        verify(port).registrar(comGasto, AGORA);
        verify(port, never()).registrar(eq(new RegistroUso("c1", "m1", "ana", "ANTHROPIC", "m", UsoTokens.ZERO)),
                any());
    }

    @Test
    void preco_do_modelo_vale_antes_do_do_provedor_e_a_escrita_no_cache_tem_preco_proprio() {
        when(port.usoDaConversa("c1")).thenReturn(List.of(
                // 1M de cada: 2 + 10 + 0,10 + 4 = 16,10
                new UsoTurno("m1", "ANTHROPIC", "claude-sonnet-5-5", new UsoTokens(1_000_000, 1_000_000, 1_000_000,
                        1_000_000)),
                // Haiku pelo preço do modelo: 0,10 + 0,50 = 0,60
                new UsoTurno("m2", "ANTHROPIC", "claude-haiku-5-5", new UsoTokens(1_000_000, 1_000_000, 0, 0)),
                // Falhou sem resposta: conta no total, não aparece por mensagem
                new UsoTurno(null, "ANTHROPIC", "claude-sonnet-5-5", new UsoTokens(500_000, 0, 0, 0))));

        UsoConversa uso = service.usoDaConversa("c1", true);

        assertThat(uso.respostas()).isEqualTo(3);
        assertThat(uso.total()).isEqualTo(new UsoTokens(2_500_000, 2_000_000, 1_000_000, 1_000_000));
        assertThat(uso.custoEstimado()).isEqualByComparingTo("17.70");
        assertThat(uso.moeda()).isEqualTo("USD");
        assertThat(uso.porMensagem()).containsOnlyKeys("m1", "m2");
        assertThat(uso.total().contaNoLimite()).isEqualTo(5_500_000);
    }

    @Test
    void sem_permissao_de_custo_ou_sem_preco_o_custo_fica_nulo() {
        when(port.usoDaConversa("c1")).thenReturn(List.of(
                new UsoTurno("m1", "ANTHROPIC", "claude-sonnet-5-5", new UsoTokens(10, 10, 0))));
        when(port.usoDaConversa("c2")).thenReturn(List.of(
                new UsoTurno("m1", "OPENAI", "gpt-5.5", new UsoTokens(10, 10, 0))));

        assertThat(service.usoDaConversa("c1", false).custoEstimado()).isNull();
        assertThat(service.usoDaConversa("c1", false).moeda()).isNull();
        assertThat(service.usoDaConversa("c2", true).custoEstimado()).as("OpenAI sem preço").isNull();
        assertThat(service.usoDaConversa("vazia", true)).isEqualTo(UsoConversa.VAZIO);
    }

    @Test
    void uso_do_usuario_soma_os_modelos_do_mes_no_fuso_da_loja() {
        Instant inicio = YearMonth.of(2026, 12).atDay(1).atStartOfDay(FUSO).toInstant();
        Instant fim = YearMonth.of(2027, 1).atDay(1).atStartOfDay(FUSO).toInstant();
        when(port.usoDoUsuario("ana", inicio, fim)).thenReturn(List.of(
                new UsoAgrupado("ana", "ANTHROPIC", "claude-sonnet-5-5", 2, new UsoTokens(100, 50, 10)),
                new UsoAgrupado("ana", "ANTHROPIC", "claude-haiku-5-5", 3, new UsoTokens(30, 5, 0, 20))));

        UsoProprio uso = service.usoDoUsuario("ana", YearMonth.of(2026, 12), false);

        assertThat(uso.respostas()).isEqualTo(5);
        assertThat(uso.uso()).isEqualTo(new UsoTokens(130, 55, 10, 20));
        assertThat(uso.custoEstimado()).isNull();
    }

    @Test
    void relatorio_do_mes_e_limite_usam_o_registro_de_uso() {
        when(port.usoPorUsuario(any(), any())).thenReturn(List.of(
                new UsoAgrupado("ana", "ANTHROPIC", "claude-haiku-5-5", 1, new UsoTokens(1_000_000, 0, 0)),
                new UsoAgrupado("bia", "GEMINI", "gemini-3.5-flash", 1, new UsoTokens(10, 0, 0))));
        when(integracao.monthlyTokenLimit()).thenReturn(Optional.of(100L));
        when(port.tokensNoLimite(any(), any())).thenReturn(100L);

        UsoMensal mes = service.usoDoMes(YearMonth.of(2026, 12));

        assertThat(mes.usuarios()).extracting(UsoMensal.PorUsuario::username).containsExactly("ana", "bia");
        assertThat(mes.usuarios().get(0).custoEstimado()).isEqualByComparingTo("0.10");
        assertThat(mes.usuarios().get(1).custoEstimado()).isNull();
        assertThat(mes.custoEstimado()).as("um modelo sem preço deixa o total desconhecido").isNull();
        assertThatThrownBy(service::exigirDentroDoLimite).isInstanceOf(AssistenteLimiteMensalException.class);
    }

    @Test
    void retencao_apaga_o_uso_mais_antigo_que_o_prazo() {
        when(port.excluirAntesDe(AGORA.minusSeconds(400L * 86_400))).thenReturn(7);

        assertThat(service.aplicarRetencao(400)).isEqualTo(7);
    }
}
