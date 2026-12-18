package com.cernecommerce.core.service;

import com.cernecommerce.core.domain.exception.crm.ContatoException;
import com.cernecommerce.core.domain.model.config.WhatsappConnectionStatus;
import com.cernecommerce.core.domain.model.config.WhatsappCredentials;
import com.cernecommerce.core.domain.model.config.WhatsappSendResult;
import com.cernecommerce.core.domain.model.crm.CanalContato;
import com.cernecommerce.core.domain.model.crm.ConfigOportunidades;
import com.cernecommerce.core.domain.model.crm.Customer;
import com.cernecommerce.core.domain.model.crm.CustomerStage;
import com.cernecommerce.core.domain.model.crm.LimitesOportunidade;
import com.cernecommerce.core.domain.model.crm.ModeloMensagem;
import com.cernecommerce.core.domain.model.crm.Oportunidade;
import com.cernecommerce.core.domain.model.crm.PresenteAniversario;
import com.cernecommerce.core.domain.model.crm.ResultadoContatos;
import com.cernecommerce.core.ports.in.CashbackUseCase;
import com.cernecommerce.core.ports.in.ClienteAtencaoUseCase;
import com.cernecommerce.core.ports.in.ContatoUseCase.RegistrarContatos;
import com.cernecommerce.core.ports.in.OportunidadeConfigUseCase;
import com.cernecommerce.core.ports.in.RetornoContatoUseCase;
import com.cernecommerce.core.ports.in.WhatsappIntegrationUseCase;
import com.cernecommerce.core.ports.out.SystemConfigPort;
import com.cernecommerce.core.ports.out.crm.ClienteListaQuery;
import com.cernecommerce.core.ports.out.crm.ContatoRepository;
import com.cernecommerce.core.ports.out.crm.CustomerRepository;
import com.cernecommerce.core.ports.out.crm.OportunidadesQuery;
import com.cernecommerce.core.ports.out.notification.WhatsappPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionOperations;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.LongStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** O que {@code OportunidadeConfigIT} não alcança, por rodar tudo numa transação só. */
class ContatoServiceTest {

    private final ContatoRepository contatos = mock(ContatoRepository.class);
    private final CustomerRepository customers = mock(CustomerRepository.class);
    private final WhatsappPort whatsapp = mock(WhatsappPort.class);
    private final AtomicBoolean emTransacao = new AtomicBoolean();
    private ContatoService service;

    private final TransactionOperations transacao = new TransactionOperations() {
        @Override
        public <T> T execute(TransactionCallback<T> acao) {
            emTransacao.set(true);
            try {
                return acao.doInTransaction(mock(TransactionStatus.class));
            } finally {
                emTransacao.set(false);
            }
        }
    };

    @BeforeEach
    void cenario() {
        SystemConfigPort systemConfig = mock(SystemConfigPort.class);
        when(systemConfig.getInt(anyString(), anyInt())).thenAnswer(i -> i.getArgument(1));
        when(systemConfig.getDecimal(anyString(), any())).thenAnswer(i -> i.getArgument(1));
        OportunidadeConfigUseCase config = mock(OportunidadeConfigUseCase.class);
        when(config.ler()).thenReturn(new ConfigOportunidades(LimitesOportunidade.PADRAO,
                List.of(new ModeloMensagem("resgatar", "Oi, {nome}!", "saudade", "pt_BR")),
                new PresenteAniversario(false, BigDecimal.TEN, 15)));
        WhatsappIntegrationUseCase integracao = mock(WhatsappIntegrationUseCase.class);
        when(integracao.connectionStatus()).thenReturn(WhatsappConnectionStatus.up());
        when(integracao.activeCredentials()).thenReturn(Optional.of(new WhatsappCredentials("123", "token")));
        service = new ContatoService(contatos, mock(RetornoContatoUseCase.class), customers,
                mock(ClienteAtencaoUseCase.class), systemConfig, config, mock(CashbackUseCase.class),
                new ContatoService.EnvioModeloWhatsapp(integracao, whatsapp, mock(ClienteListaQuery.class),
                        mock(OportunidadesQuery.class), systemConfig), transacao, Clock.systemUTC());
        when(contatos.resposta("chave")).thenReturn(Optional.empty());
    }

    private static RegistrarContatos comando(List<Long> ids) {
        return new RegistrarContatos("chave", Oportunidade.RESGATAR, CanalContato.WHATSAPP_API, ids, false);
    }

    @Test
    void envioPelaApi_foraDeTransacao_ateOitoAoMesmoTempo() {
        List<Long> ids = LongStream.rangeClosed(1, 20).boxed().toList();
        when(contatos.abrirEnvio(any(), any(), any())).thenReturn(true);
        when(contatos.inserir(any())).thenReturn(90L);
        when(customers.findByIds(any())).thenReturn(ids.stream().map(id -> Customer.of(id, "Ana", "85999990000",
                null, null, null, Instant.now(), CustomerStage.NOVO_LEAD)).toList());
        AtomicInteger agora = new AtomicInteger();
        AtomicInteger maximo = new AtomicInteger();
        AtomicBoolean algumEmTransacao = new AtomicBoolean();
        when(whatsapp.sendTemplate(any(), any(), any(), any(), any(), any())).thenAnswer(i -> {
            maximo.accumulateAndGet(agora.incrementAndGet(), Math::max);
            if (emTransacao.get()) {
                algumEmTransacao.set(true);
            }
            Thread.sleep(20);
            agora.decrementAndGet();
            return WhatsappSendResult.ok("wamid");
        });

        ResultadoContatos r = service.registrar(comando(ids), "maria", true);

        assertThat(r.registrados()).hasSize(20);
        assertThat(algumEmTransacao).isFalse();
        assertThat(maximo.get()).isBetween(1, 8);
        verify(contatos).fecharEnvio("chave", r);
    }

    @Test
    void chaveDeEnvioNaoTerminado_naoEnviaDeNovo() {
        when(contatos.abrirEnvio(any(), any(), any())).thenReturn(false);

        assertThatThrownBy(() -> service.registrar(comando(List.of(1L)), "maria", true))
                .isInstanceOfSatisfying(ContatoException.class,
                        e -> assertThat(e.motivo()).isEqualTo(ContatoException.Motivo.SEND_IN_PROGRESS));
        verify(whatsapp, never()).sendTemplate(any(), any(), any(), any(), any(), any());
    }
}
