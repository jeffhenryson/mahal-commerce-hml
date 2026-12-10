package com.cernecommerce.core.service;

import com.cernecommerce.core.domain.model.dashboard.Atencao;
import com.cernecommerce.core.domain.model.estoque.ReorderAlertCounts;
import com.cernecommerce.core.ports.in.ContagemCegaUseCase;
import com.cernecommerce.core.ports.out.dashboard.DashboardRepository;
import com.cernecommerce.core.ports.out.estoque.ReorderPointRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DashboardServiceTest {

    private static final Instant AGORA = Instant.parse("2026-12-02T21:00:00Z");

    @Mock DashboardRepository repository;
    @Mock ReorderPointRepository reorderPointRepository;

    @Mock ContagemCegaUseCase contagens;
    @Mock com.cernecommerce.core.ports.in.ClienteAtencaoUseCase clienteAtencao;

    DashboardService service;

    @BeforeEach
    void setUp() {
        service = new DashboardService(repository, reorderPointRepository, Clock.fixed(AGORA, ZoneOffset.UTC));
    }

    @Test
    void atencao_tudoEmOrdemEhListaVazia() {
        when(reorderPointRepository.countAlerts()).thenReturn(ReorderAlertCounts.ZERO);
        when(repository.marcadosVencidos(any())).thenReturn(new Atencao.MarcadosVencidos(0, BigDecimal.ZERO));
        when(repository.caixasAbertosAntesDe(any())).thenReturn(List.of());
        when(repository.pedidosAppPendentesAntesDe(any())).thenReturn(new Atencao.PedidosParados(0, null));
        when(repository.mesasAbertasAntesDe(any())).thenReturn(new Atencao.MesasAbertas(0, null, null));
        when(repository.carrinhosComItensDesde(any())).thenReturn(new Atencao.Carrinhos(0, null));

        assertThat(service.atencao(false, false)).isEmpty();
    }

    @Test
    void atencao_juntaOsQuatroPontosComAcaoEMaisGravePrimeiro() {
        when(reorderPointRepository.countAlerts()).thenReturn(new ReorderAlertCounts(0, 3));
        when(repository.marcadosVencidos(LocalDate.parse("2026-12-02")))
                .thenReturn(new Atencao.MarcadosVencidos(2, new BigDecimal("85.50")));
        // Caixa esquecido: 16h (a loja vira a madrugada; 12h dava alarme falso).
        when(repository.caixasAbertosAntesDe(AGORA.minusSeconds(16 * 3600))).thenReturn(List.of(
                new Atencao.CaixaAberto(407L, "maria", AGORA.minusSeconds(26 * 3600), new BigDecimal("6140.00"))));
        when(repository.pedidosAppPendentesAntesDe(AGORA.minusSeconds(600)))
                .thenReturn(new Atencao.PedidosParados(1, AGORA.minusSeconds(25 * 60)));
        when(repository.mesasAbertasAntesDe(AGORA.minusSeconds(4 * 3600)))
                .thenReturn(new Atencao.MesasAbertas(1, "Mesa 02", AGORA.minusSeconds(5 * 3600)));
        when(repository.carrinhosComItensDesde(AGORA.minusSeconds(24 * 3600)))
                .thenReturn(new Atencao.Carrinhos(1, AGORA.minusSeconds(40 * 60)));

        List<Atencao.Item> itens = service.atencao(false, false);

        assertThat(itens).extracting(Atencao.Item::tipo, Atencao.Item::titulo, Atencao.Item::link)
                .containsExactly(
                        tuple(Atencao.Tipo.CAIXA_ABERTO, "Caixa #407 aberto há 1 dia", "/app/vendas/caixas"),
                        tuple(Atencao.Tipo.PEDIDOS_APP_PARADOS, "1 pedido do app esperando", "/app/central-pedidos/app"),
                        tuple(Atencao.Tipo.ESTOQUE_BAIXO, "3 produtos abaixo do mínimo", "/app/estoque/alertas"),
                        tuple(Atencao.Tipo.MARCADOS_VENCIDOS, "2 marcados vencidos", "/app/vendas/marcados"),
                        tuple(Atencao.Tipo.MESAS_ABERTAS, "Mesa 02 aberta há 5h", "/app/salao/mesas"),
                        tuple(Atencao.Tipo.CARRINHOS, "1 pedido no carrinho do app", "/app/central-pedidos/app"));
        assertThat(itens.get(0).detalhe()).isEqualTo("R$ 6.140,00 vendidos · aberto por maria");
        assertThat(itens.get(0).total()).isEqualByComparingTo("6140.00");
        assertThat(itens.get(3).detalhe()).isEqualTo("Total de R$ 85,50");
        assertThat(itens.get(1).detalhe()).isEqualTo("O mais antigo há 25 min");
        assertThat(itens.get(5).detalhe()).isEqualTo("Parado há 40 min");
        assertThat(itens).allSatisfy(i -> assertThat(i.acao()).isNotBlank());
    }

    @Test
    void atividade_limitaEOlha48h() {
        when(repository.vendasRecentes(any(), anyInt())).thenReturn(List.of());
        when(repository.eventosRecentes(any(), any(), anyInt())).thenReturn(List.of());

        assertThat(service.atividade(500)).isEmpty();

        verify(repository).vendasRecentes(AGORA.minusSeconds(48 * 3600), 200);
    }

    private DashboardService comContagens() {
        when(reorderPointRepository.countAlerts()).thenReturn(ReorderAlertCounts.ZERO);
        when(repository.marcadosVencidos(any())).thenReturn(new Atencao.MarcadosVencidos(0, BigDecimal.ZERO));
        when(repository.caixasAbertosAntesDe(any())).thenReturn(List.of());
        when(repository.pedidosAppPendentesAntesDe(any())).thenReturn(new Atencao.PedidosParados(0, null));
        when(repository.mesasAbertasAntesDe(any())).thenReturn(new Atencao.MesasAbertas(0, null, null));
        when(repository.carrinhosComItensDesde(any())).thenReturn(new Atencao.Carrinhos(0, null));
        return new DashboardService(repository, reorderPointRepository, null, contagens, clienteAtencao,
                Clock.fixed(AGORA, ZoneOffset.UTC));
    }

    private static ContagemCegaUseCase.AguardandoAprovacao contagem(long id, int numero, int diferencas, String custo,
            int caixasFaltando) {
        return new ContagemCegaUseCase.AguardandoAprovacao(id, numero, new ContagemCegaUseCase.Totais(200, diferencas,
                new BigDecimal(custo), BigDecimal.ZERO, caixasFaltando));
    }

    @Test
    void contagemAguardando_perigoComCaixaFaltando_senaoAlerta() {
        DashboardService comContagens = comContagens();
        when(contagens.aguardandoAprovacao()).thenReturn(List.of(contagem(30L, 11, 0, "0.00", 0),
                contagem(31L, 12, 7, "-184.30", 1)));

        List<Atencao.Item> itens = comContagens.atencao(true, false);

        assertThat(itens).extracting(Atencao.Item::nivel, Atencao.Item::titulo, Atencao.Item::detalhe,
                        Atencao.Item::link)
                .containsExactly(
                        tuple(Atencao.Nivel.PERIGO, "Contagem #12 aguardando aprovação",
                                "7 diferenças · −R$ 184,30 (custo)", "/app/estoque/contagem?id=31"),
                        tuple(Atencao.Nivel.ALERTA, "Contagem #11 aguardando aprovação", "Sem diferenças",
                                "/app/estoque/contagem?id=30"));
        assertThat(itens).allSatisfy(i -> assertThat(i.tipo()).isEqualTo(Atencao.Tipo.CONTAGEM_REVISAO));
    }

    @Test
    void contagemAguardando_quemNaoGerenciaEstoqueNaoVe() {
        assertThat(comContagens().atencao(false, false)).isEmpty();
        verifyNoInteractions(contagens);
    }

    @Test
    void clientesDeOlhoParaRevisar_soParaQuemGerencia() {
        DashboardService dashboard = comContagens();

        assertThat(dashboard.atencao(false, false)).isEmpty();
        verifyNoInteractions(clienteAtencao);

        when(clienteAtencao.paraRevisar()).thenReturn(2L);
        assertThat(dashboard.atencao(false, true)).singleElement().satisfies(item -> {
            assertThat(item.tipo()).isEqualTo(Atencao.Tipo.ATENCAO_REVISAR);
            assertThat(item.titulo()).isEqualTo("2 clientes de olho para revisar");
            assertThat(item.link()).isEqualTo("/app/crm/clientes");
        });
    }
}
