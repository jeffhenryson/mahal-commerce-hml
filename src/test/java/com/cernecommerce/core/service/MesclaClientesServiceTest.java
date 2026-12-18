package com.cernecommerce.core.service;

import com.cernecommerce.core.domain.exception.crm.CustomerNotFoundException;
import com.cernecommerce.core.domain.exception.crm.MesclaClientesException;
import com.cernecommerce.core.domain.exception.crm.MesclaClientesException.Motivo;
import com.cernecommerce.core.domain.model.crm.ClienteAtencao;
import com.cernecommerce.core.domain.model.crm.Customer;
import com.cernecommerce.core.domain.model.crm.CustomerStage;
import com.cernecommerce.core.domain.model.crm.LadoMescla;
import com.cernecommerce.core.domain.model.crm.MotivoAtencao;
import com.cernecommerce.core.domain.model.crm.NivelAtencao;
import com.cernecommerce.core.ports.in.ReceivableUseCase;
import com.cernecommerce.core.ports.out.cashback.CashbackEntryRepository;
import com.cernecommerce.core.ports.out.crm.ClienteAtencaoRepository;
import com.cernecommerce.core.ports.out.crm.CustomerInsightsRepository;
import com.cernecommerce.core.ports.out.crm.CustomerRepository;
import com.cernecommerce.core.ports.out.crm.CustomerTagRepository;
import com.cernecommerce.core.ports.out.crm.MesclaClientesRepository;
import com.cernecommerce.core.ports.out.ecommerce.CentralPedidosConfigRepository;
import com.cernecommerce.core.ports.out.pdv.ComandaRepository;
import com.cernecommerce.core.ports.out.salao.SalaoAutoatendimentoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Answers;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Ordem, bloqueios e a atenção na mescla de clientes; os dados movidos são do MesclaClientesIT. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class MesclaClientesServiceTest {

    private static final Instant AGORA = Instant.parse("2031-03-20T15:00:00Z");

    @Mock MesclaClientesRepository mescla;
    @Mock CustomerRepository customers;
    @Mock CustomerTagRepository tags;
    @Mock CustomerInsightsRepository insights;
    @Mock ClienteAtencaoRepository atencao;
    @Mock CashbackEntryRepository cashback;
    @Mock ReceivableUseCase fiado;
    @Mock ComandaRepository comandas;
    @Mock SalaoAutoatendimentoRepository salao;
    @Mock(answer = Answers.RETURNS_DEEP_STUBS) CentralPedidosConfigRepository central;

    MesclaClientesService service;

    @BeforeEach
    void setUp() {
        service = new MesclaClientesService(mescla, customers, tags, insights, atencao, cashback, fiado, comandas,
                salao, central, Clock.fixed(AGORA, ZoneOffset.UTC));
        when(central.atual().expiracaoSolicitacaoMin()).thenReturn(10);
        cliente(1L, null);
        cliente(2L, null);
        when(customers.anonymize(anyLong(), any(), any())).thenReturn(true);
        when(mescla.mover(2L, 1L)).thenReturn(Map.of("sales_order", List.of(7L)));
    }

    private void cliente(Long id, String cpf) {
        when(customers.findById(id)).thenReturn(Optional.of(Customer.of(id, "Cliente " + id, "8399999000" + id, null,
                cpf, null, AGORA, CustomerStage.NOVO_LEAD)));
    }

    private void marcado(Long id, NivelAtencao nivel) {
        when(atencao.findAtiva(id)).thenReturn(Optional.of(new ClienteAtencao(id * 10, id, nivel,
                MotivoAtencao.CALOTE, "deixou três marcados em aberto", null, null, "gerente", AGORA, null, null,
                null)));
    }

    private void mesclar() {
        service.mesclar(1L, 2L, null, " duplicado ", "admin");
    }

    private void bloqueia(Motivo motivo) {
        assertThatThrownBy(this::mesclar).isInstanceOfSatisfying(MesclaClientesException.class,
                e -> assertThat(e.motivo()).isEqualTo(motivo));
        verify(mescla, never()).mover(any(), any());
        verify(customers, never()).anonymize(any(), any(), any());
        verify(customers, never()).save(any());
    }

    @Test
    void travaAntesDeLer_eAnonimizaAOrigemAntesDeGravarODestino() {
        mesclar();

        InOrder ordem = inOrder(mescla, customers, insights);
        ordem.verify(mescla).travar(1L, 2L);
        ordem.verify(customers).findById(1L);
        ordem.verify(mescla).mover(2L, 1L);
        ordem.verify(customers).anonymize(2L, Customer.NOME_ANONIMIZADO, AGORA);
        ordem.verify(mescla).registrar(2L, 1L, "duplicado", Map.of("sales_order", List.of(7L)), "admin", AGORA);
        ordem.verify(customers).save(any());
        ordem.verify(insights).recalculateSegments(1L, AGORA);
    }

    @Test
    void metricasDoDestino_saoRefeitas() {
        List<Long> avisados = new java.util.ArrayList<>();
        service.setMetricasCliente(avisados::add);

        mesclar();

        org.assertj.core.api.Assertions.assertThat(avisados).containsExactly(1L);
    }

    @Test
    void bloqueios() {
        when(mescla.temConta(2L)).thenReturn(true);
        bloqueia(Motivo.MERGE_APP_ACCOUNT);

        when(mescla.temConta(2L)).thenReturn(false);
        when(salao.existsPendenteDoCliente(2L, AGORA.minusSeconds(600))).thenReturn(true);
        bloqueia(Motivo.MERGE_OPEN_COMANDA);

        when(salao.existsPendenteDoCliente(2L, AGORA.minusSeconds(600))).thenReturn(false);
        when(comandas.findOpenIdsByCustomerId(2L)).thenReturn(List.of(5L));
        bloqueia(Motivo.MERGE_OPEN_COMANDA);

        cliente(1L, "11111111111");
        cliente(2L, "22222222222");
        bloqueia(Motivo.MERGE_CPF_CONFLICT);
    }

    @Test
    void contaEComandaDoDestino_naoBloqueiam() {
        when(mescla.temConta(1L)).thenReturn(true);
        when(comandas.findOpenIdsByCustomerId(1L)).thenReturn(List.of(5L));

        mesclar();

        verify(mescla).mover(2L, 1L);
    }

    @Test
    void mesmoCliente_eCampoDesconhecido_saoRecusados() {
        assertThatThrownBy(() -> service.mesclar(1L, 1L, null, "x", "admin"))
                .isInstanceOfSatisfying(MesclaClientesException.class,
                        e -> assertThat(e.motivo()).isEqualTo(Motivo.MERGE_SAME_CUSTOMER));
        assertThatThrownBy(() -> service.mesclar(1L, 2L, Map.of("apelido", LadoMescla.ORIGEM), "x", "admin"))
                .isInstanceOfSatisfying(MesclaClientesException.class,
                        e -> assertThat(e.motivo()).isEqualTo(Motivo.MERGE_INVALID_FIELD))
                .hasMessageContaining("apelido");
        verify(mescla, never()).mover(any(), any());
    }

    @Test
    void origemJaMesclada_404ComQuemFicou() {
        when(customers.findById(2L)).thenReturn(Optional.empty());
        when(customers.findMergedInto(2L)).thenReturn(Optional.of(9L));

        assertThatThrownBy(this::mesclar).isInstanceOfSatisfying(CustomerNotFoundException.class,
                e -> assertThat(e.mergedInto()).isEqualTo(9L));
    }

    @Test
    void atencaoNosDois_encerraAMenor_eNoEmpateFicaADoDestino() {
        marcado(1L, NivelAtencao.OBSERVAR);
        marcado(2L, NivelAtencao.CONFIRMADO);
        mesclar();
        marcado(1L, NivelAtencao.SUSPEITO);
        marcado(2L, NivelAtencao.SUSPEITO);
        mesclar();

        ArgumentCaptor<ClienteAtencao> encerradas = ArgumentCaptor.forClass(ClienteAtencao.class);
        verify(atencao, org.mockito.Mockito.times(2)).save(encerradas.capture());
        assertThat(encerradas.getAllValues()).extracting(ClienteAtencao::id).containsExactly(10L, 20L);
        assertThat(encerradas.getAllValues()).allSatisfy(a -> assertThat(a.removidoEm()).isEqualTo(AGORA));
    }

    @Test
    void atencaoSoNaOrigem_naoEncerraNada() {
        marcado(2L, NivelAtencao.OBSERVAR);

        mesclar();

        verify(atencao, never()).save(any(ClienteAtencao.class));
    }
}
