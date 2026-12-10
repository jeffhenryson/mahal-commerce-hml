package com.cernecommerce.core.service;

import com.cernecommerce.core.domain.exception.crm.AtencaoNotActiveException;
import com.cernecommerce.core.domain.exception.crm.CustomerNotFoundException;
import com.cernecommerce.core.domain.exception.crm.InvalidAtencaoException;
import com.cernecommerce.core.domain.exception.pedido.OrderNotFoundException;
import com.cernecommerce.core.domain.model.crm.ClienteAtencao;
import com.cernecommerce.core.domain.model.crm.ClienteOcorrencia;
import com.cernecommerce.core.domain.model.crm.Customer;
import com.cernecommerce.core.domain.model.crm.CustomerStage;
import com.cernecommerce.core.domain.model.crm.MotivoAtencao;
import com.cernecommerce.core.domain.model.crm.NivelAtencao;
import com.cernecommerce.core.ports.in.ClienteAtencaoUseCase.Alteracao;
import com.cernecommerce.core.ports.in.ClienteAtencaoUseCase.Marcacao;
import com.cernecommerce.core.ports.in.ClienteAtencaoUseCase.NovaOcorrencia;
import com.cernecommerce.core.ports.out.SystemConfigPort;
import com.cernecommerce.core.ports.out.crm.ClienteAtencaoRepository;
import com.cernecommerce.core.ports.out.crm.CustomerRepository;
import com.cernecommerce.core.ports.out.pedido.OrderRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** V231 — regras dos clientes "de olho". */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ClienteAtencaoServiceTest {

    /** 22h30 de 09/12 em São Paulo, já dia 10 em UTC: "hoje" tem que ser o dia da loja. */
    private static final Instant AGORA = Instant.parse("2026-12-10T01:30:00Z");
    private static final String DESCRICAO = "Levou duas essências sem pagar";

    @Mock ClienteAtencaoRepository repository;
    @Mock CustomerRepository customerRepository;
    @Mock OrderRepository orderRepository;
    @Mock SystemConfigPort systemConfig;

    ClienteAtencaoService service;

    @BeforeEach
    void setUp() {
        service = new ClienteAtencaoService(repository, customerRepository, orderRepository, systemConfig,
                Clock.fixed(AGORA, ZoneOffset.UTC));
        when(customerRepository.findById(7L)).thenReturn(Optional.of(Customer.of(7L, "Ana", "83999990000", null, null,
                null, AGORA, CustomerStage.NOVO_LEAD)));
        when(repository.findAtiva(7L)).thenReturn(Optional.empty());
        when(repository.findOcorrencias(7L)).thenReturn(List.of());
        when(repository.findRemovidas(7L)).thenReturn(List.of());
        when(repository.save(any(ClienteAtencao.class))).thenAnswer(inv -> inv.getArgument(0));
        when(systemConfig.getBoolean(any(), anyBoolean())).thenAnswer(inv -> inv.getArgument(1));
    }

    private void ativa(NivelAtencao nivel) {
        when(repository.findAtiva(7L)).thenReturn(Optional.of(new ClienteAtencao(3L, 7L, nivel, MotivoAtencao.FURTO,
                DESCRICAO, "Chamar o gerente", LocalDate.of(2027, 1, 5), "ana", AGORA, null, null, null)));
    }

    private ClienteAtencao salva() {
        ArgumentCaptor<ClienteAtencao> captor = ArgumentCaptor.forClass(ClienteAtencao.class);
        verify(repository).save(captor.capture());
        return captor.getValue();
    }

    private static NovaOcorrencia ocorrencia(NivelAtencao novoNivel) {
        return new NovaOcorrencia(LocalDateTime.of(2026, 12, 9, 21, 10), DESCRICAO, null, null, null, novoNivel);
    }

    @Test
    void marcar_semData_revisaEm90DiasNoCalendarioDaLoja() {
        Alteracao alteracao = service.marcar(7L,
                new Marcacao(NivelAtencao.SUSPEITO, MotivoAtencao.FURTO, "  " + DESCRICAO + "  ", " ", null), "gerente");

        ClienteAtencao nova = salva();
        assertThat(nova.revisarEm()).isEqualTo(LocalDate.of(2026, 12, 9).plusDays(90));
        assertThat(nova.descricao()).isEqualTo(DESCRICAO);
        assertThat(nova.orientacao()).isNull();
        assertThat(alteracao.nivelAntes()).isNull();
        assertThat(alteracao.nivelDepois()).isEqualTo(NivelAtencao.SUSPEITO);
    }

    @Test
    void marcar_comMarcacaoAtiva_alteraAMesmaEMantemQuemMarcouEARevisao() {
        ativa(NivelAtencao.CONFIRMADO);

        Alteracao alteracao = service.marcar(7L,
                new Marcacao(NivelAtencao.OBSERVAR, MotivoAtencao.CALOTE, DESCRICAO, null, null), "outro");

        ClienteAtencao alterada = salva();
        assertThat(alterada.id()).isEqualTo(3L);
        assertThat(alterada.marcadoPor()).isEqualTo("ana");
        assertThat(alterada.revisarEm()).isEqualTo(LocalDate.of(2027, 1, 5));
        assertThat(alteracao.nivelAntes()).isEqualTo(NivelAtencao.CONFIRMADO);
        assertThat(alteracao.nivelDepois()).isEqualTo(NivelAtencao.OBSERVAR);
    }

    @Test
    void descricaoCurta_recusaNaMarcacaoENaOcorrencia() {
        assertThatThrownBy(() -> service.marcar(7L,
                new Marcacao(NivelAtencao.OBSERVAR, MotivoAtencao.OUTRO, "curta              ", null, null), "g"))
                .isInstanceOf(InvalidAtencaoException.class).hasMessageContaining("20");
        assertThatThrownBy(() -> service.registrarOcorrencia(7L,
                new NovaOcorrencia(LocalDateTime.now(), "curta", null, null, null, null), "g"))
                .isInstanceOf(InvalidAtencaoException.class);
        verify(repository, never()).save(any(ClienteAtencao.class));
    }

    @Test
    void ocorrencia_semMarcacao_criaUmaEmObservar() {
        Alteracao alteracao = service.registrarOcorrencia(7L, ocorrencia(null), "gerente");

        ClienteAtencao nova = salva();
        assertThat(nova.nivel()).isEqualTo(NivelAtencao.OBSERVAR);
        assertThat(nova.motivo()).isEqualTo(MotivoAtencao.OUTRO);
        assertThat(nova.descricao()).isEqualTo(DESCRICAO);
        assertThat(alteracao.nivelAntes()).isNull();
        verify(repository).save(any(ClienteOcorrencia.class));
    }

    @Test
    void ocorrencia_sobeONivel() {
        ativa(NivelAtencao.OBSERVAR);

        service.registrarOcorrencia(7L, ocorrencia(NivelAtencao.CONFIRMADO), "gerente");

        assertThat(salva().nivel()).isEqualTo(NivelAtencao.CONFIRMADO);
    }

    @Test
    void ocorrencia_nuncaDesceONivel() {
        ativa(NivelAtencao.SUSPEITO);

        Alteracao alteracao = service.registrarOcorrencia(7L, ocorrencia(NivelAtencao.OBSERVAR), "gerente");

        verify(repository, never()).save(any(ClienteAtencao.class));
        verify(repository).save(any(ClienteOcorrencia.class));
        assertThat(alteracao.nivelDepois()).isEqualTo(NivelAtencao.SUSPEITO);
    }

    @Test
    void ocorrencia_comPedidoInexistente_recusa() {
        when(orderRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.registrarOcorrencia(7L, new NovaOcorrencia(
                LocalDateTime.of(2026, 12, 9, 21, 10), DESCRICAO, null, null, 99L, null), "g"))
                .isInstanceOf(OrderNotFoundException.class);
    }

    @Test
    void remover_encerraAMarcacaoSemApagarNada() {
        ativa(NivelAtencao.SUSPEITO);

        Alteracao alteracao = service.remover(7L, " Era engano ", "gerente");

        ClienteAtencao removida = salva();
        assertThat(removida.removidoEm()).isEqualTo(AGORA);
        assertThat(removida.removidoPor()).isEqualTo("gerente");
        assertThat(removida.motivoRemocao()).isEqualTo("Era engano");
        assertThat(alteracao.nivelDepois()).isNull();
        verify(repository, never()).deleteAllByCustomerId(any());
    }

    @Test
    void remover_motivoCurtoOuClienteNaoMarcado_recusa() {
        assertThatThrownBy(() -> service.remover(7L, "ok", "g")).isInstanceOf(InvalidAtencaoException.class);
        assertThatThrownBy(() -> service.remover(7L, "Era engano", "g")).isInstanceOf(AtencaoNotActiveException.class);
    }

    @Test
    void clienteInexistente_404() {
        when(customerRepository.findById(8L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.detalhe(8L)).isInstanceOf(CustomerNotFoundException.class);
    }

    @Test
    void bloqueiaFiado_soConfirmadoEComAConfiguracaoLigada() {
        ativa(NivelAtencao.SUSPEITO);
        assertThat(service.bloqueiaFiado(7L)).isFalse();

        ativa(NivelAtencao.CONFIRMADO);
        assertThat(service.bloqueiaFiado(7L)).isTrue();

        when(systemConfig.getBoolean(eq(ClienteAtencaoService.BLOQUEAR_FIADO_KEY), anyBoolean())).thenReturn(false);
        assertThat(service.bloqueiaFiado(7L)).isFalse();
    }

    @Test
    void foraDeCampanhas_respeitaAConfiguracao() {
        when(repository.findMarcados()).thenReturn(Set.of(7L));
        assertThat(service.foraDeCampanhas()).containsExactly(7L);

        when(systemConfig.getBoolean(eq(ClienteAtencaoService.EXCLUIR_DE_CAMPANHAS_KEY), anyBoolean()))
                .thenReturn(false);
        assertThat(service.foraDeCampanhas()).isEmpty();
    }

    @Test
    void paraRevisar_usaODiaDaLoja() {
        service.paraRevisar();

        verify(repository).countParaRevisar(LocalDate.of(2026, 12, 9));
    }
}
