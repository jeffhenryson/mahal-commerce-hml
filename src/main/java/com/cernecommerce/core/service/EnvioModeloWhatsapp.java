package com.cernecommerce.core.service;

import com.cernecommerce.core.domain.exception.crm.ContatoException;
import com.cernecommerce.core.domain.model.config.WhatsappCredentials;
import com.cernecommerce.core.domain.model.config.WhatsappSendResult;
import com.cernecommerce.core.domain.model.crm.ClienteMetricas;
import com.cernecommerce.core.domain.model.crm.CriteriosCliente;
import com.cernecommerce.core.domain.model.crm.Customer;
import com.cernecommerce.core.domain.model.crm.CustomerFilter;
import com.cernecommerce.core.domain.model.crm.DadosOportunidade.Detalhes;
import com.cernecommerce.core.domain.model.crm.ModeloMensagem;
import com.cernecommerce.core.domain.model.crm.PadraoDeCompra;
import com.cernecommerce.core.ports.in.WhatsappIntegrationUseCase;
import com.cernecommerce.core.ports.out.SystemConfigPort;
import com.cernecommerce.core.ports.out.crm.ClienteListaQuery;
import com.cernecommerce.core.ports.out.crm.OportunidadesQuery;
import com.cernecommerce.core.ports.out.notification.WhatsappPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Monta e envia a mensagem de uma oportunidade pelo template aprovado da loja. */
public class EnvioModeloWhatsapp {

    private static final Logger log = LoggerFactory.getLogger(EnvioModeloWhatsapp.class);
    private static final int EM_PARALELO = 8;

    /** @param numero no formato da Meta */
    record Envio(Long customerId, String numero, String mensagem) {
    }

    private final WhatsappIntegrationUseCase integracao;
    private final WhatsappPort whatsapp;
    private final ClienteListaQuery clienteLista;
    private final OportunidadesQuery oportunidades;
    private final SegmentoSalvoService.BuscaClientes busca;

    public EnvioModeloWhatsapp(WhatsappIntegrationUseCase integracao, WhatsappPort whatsapp,
            ClienteListaQuery clienteLista, OportunidadesQuery oportunidades, SystemConfigPort systemConfig) {
        this.integracao = integracao;
        this.whatsapp = whatsapp;
        this.clienteLista = clienteLista;
        this.oportunidades = oportunidades;
        this.busca = new SegmentoSalvoService.BuscaClientes(clienteLista, systemConfig);
    }

    /** Pode consultar a Meta: chamar fora de transação. */
    WhatsappCredentials credenciais() {
        if (!integracao.connectionStatus().connected()) {
            throw new ContatoException(ContatoException.Motivo.CHANNEL_OFFLINE);
        }
        return integracao.activeCredentials()
                .orElseThrow(() -> new ContatoException(ContatoException.Motivo.CHANNEL_OFFLINE));
    }

    List<Envio> preparar(ModeloMensagem modelo, Collection<Customer> clientes, Instant agora) {
        if (clientes.isEmpty()) {
            return List.of();
        }
        List<Long> ids = clientes.stream().map(Customer::id).toList();
        Map<Long, ClienteMetricas> metricas = clienteLista.listarTodos(busca.consulta(CustomerFilter.searchOnly(null)
                .comCriterios(CriteriosCliente.NENHUM.comIds(ids)))).stream()
                .collect(Collectors.toMap(ClienteMetricas::customerId, Function.identity()));
        Map<Long, Detalhes> detalhes = oportunidades.detalhes(ids);
        LocalDate hoje = LocalDate.ofInstant(agora, PadraoDeCompra.ZONA_LOJA);
        return clientes.stream().map(c -> {
            ClienteMetricas m = metricas.get(c.id());
            Detalhes d = detalhes.getOrDefault(c.id(), Detalhes.NENHUM);
            Long dias = m == null || m.ultimaCompraEm() == null ? null : Math.max(0, ChronoUnit.DAYS.between(
                    LocalDate.ofInstant(m.ultimaCompraEm(), PadraoDeCompra.ZONA_LOJA), hoje));
            return new Envio(c.id(), AutomationDispatchService.toWhatsAppNumber(c.contato()), modelo.montar(c.nome(),
                    d.produtoFavorito() == null ? null : d.produtoFavorito().nome(), m == null ? null : m.cashback(),
                    dias));
        }).toList();
    }

    /** Espera todos. Chamar fora de transação: com 200 clientes pode levar minutos. @return quem não recebeu */
    Set<Long> enviar(WhatsappCredentials credenciais, ModeloMensagem modelo, List<Envio> envios) {
        Set<Long> falhas = ConcurrentHashMap.newKeySet();
        if (envios.isEmpty()) {
            return falhas;
        }
        try (ExecutorService executor = Executors.newFixedThreadPool(Math.min(EM_PARALELO, envios.size()))) {
            for (Envio e : envios) {
                executor.execute(() -> {
                    String erro = enviar(credenciais, modelo, e);
                    if (erro != null) {
                        log.warn("crm.contato.envio-falhou customerId={} template={} erro={}", e.customerId(),
                                modelo.templateMeta(), erro);
                        falhas.add(e.customerId());
                    }
                });
            }
        }
        return falhas;
    }

    /** @return o erro, ou nulo */
    private String enviar(WhatsappCredentials credenciais, ModeloMensagem modelo, Envio e) {
        try {
            WhatsappSendResult r = whatsapp.sendTemplate(credenciais.phoneNumberId(), credenciais.accessToken(),
                    e.numero(), modelo.templateMeta(), modelo.templateIdioma(), List.of(e.mensagem()));
            return r.success() ? null : String.valueOf(r.error());
        } catch (RuntimeException ex) {
            return ex.toString();
        }
    }
}
