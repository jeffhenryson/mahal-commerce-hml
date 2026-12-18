package com.cernecommerce.core.service;

import com.cernecommerce.core.domain.exception.crm.ContatoException;
import com.cernecommerce.core.domain.exception.crm.ContatoException.Motivo;
import com.cernecommerce.core.domain.model.config.WhatsappCredentials;
import com.cernecommerce.core.domain.model.crm.CanalContato;
import com.cernecommerce.core.domain.model.crm.ContatoCliente;
import com.cernecommerce.core.domain.model.crm.Customer;
import com.cernecommerce.core.domain.model.crm.ModeloMensagem;
import com.cernecommerce.core.domain.model.crm.Oportunidade;
import com.cernecommerce.core.domain.model.crm.PadraoDeCompra;
import com.cernecommerce.core.domain.model.crm.PresenteAniversario;
import com.cernecommerce.core.domain.model.crm.PresenteAniversario.Situacao;
import com.cernecommerce.core.domain.model.crm.ResultadoContatos;
import com.cernecommerce.core.domain.model.crm.ResultadoContatos.ContatoIgnorado;
import com.cernecommerce.core.domain.model.crm.ResultadoContatos.ContatoRegistrado;
import com.cernecommerce.core.ports.in.CashbackUseCase;
import com.cernecommerce.core.ports.in.ClienteAtencaoUseCase;
import com.cernecommerce.core.ports.in.ContatoUseCase;
import com.cernecommerce.core.ports.in.OportunidadeConfigUseCase;
import com.cernecommerce.core.ports.in.RetornoContatoUseCase;
import com.cernecommerce.core.ports.out.SystemConfigPort;
import com.cernecommerce.core.ports.out.crm.ContatoRepository;
import com.cernecommerce.core.ports.out.crm.CustomerRepository;
import com.cernecommerce.core.service.EnvioModeloWhatsapp.Envio;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionOperations;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Ver {@link ContatoUseCase}. Sem {@code @Transactional} na classe: o envio pela API fica entre duas transações, para não
 * prender uma conexão enquanto a Meta responde.
 */
public class ContatoService implements ContatoUseCase {

    private static final Duration PRAZO_PARA_DESFAZER = Duration.ofHours(24);

    /** @param envios quem ainda precisa receber a mensagem; vazio fora de {@code WHATSAPP_API} */
    private record Gravado(ResultadoContatos resultado, List<Envio> envios) {
    }

    private final ContatoRepository contatos;
    private final RetornoContatoUseCase retorno;
    private final CustomerRepository customers;
    private final ClienteAtencaoUseCase atencao;
    private final SystemConfigPort systemConfig;
    private final OportunidadeConfigUseCase config;
    private final CashbackUseCase cashback;
    private final EnvioModeloWhatsapp whatsapp;
    private final TransactionOperations transacao;
    private final Clock clock;

    public ContatoService(ContatoRepository contatos, RetornoContatoUseCase retorno, CustomerRepository customers,
            ClienteAtencaoUseCase atencao, SystemConfigPort systemConfig, OportunidadeConfigUseCase config,
            CashbackUseCase cashback, EnvioModeloWhatsapp whatsapp, TransactionOperations transacao, Clock clock) {
        this.contatos = contatos;
        this.retorno = retorno;
        this.customers = customers;
        this.atencao = atencao;
        this.systemConfig = systemConfig;
        this.config = config;
        this.cashback = cashback;
        this.whatsapp = whatsapp;
        this.transacao = transacao;
        this.clock = clock;
    }

    @Override
    public ResultadoContatos registrar(RegistrarContatos comando, String username, boolean verAtencao) {
        if (comando.canal() == CanalContato.AUTOMACAO) {
            throw new IllegalArgumentException("canal AUTOMACAO é gravado só pelo sistema");
        }
        if (comando.presente() && comando.oportunidade() != Oportunidade.ANIVERSARIANTES) {
            throw new IllegalArgumentException("presente só vale com a oportunidade aniversariantes");
        }
        ResultadoContatos resultado = contatos.resposta(comando.chave())
                .orElseGet(() -> comando.canal() == CanalContato.WHATSAPP_API ? enviar(comando, username)
                        : transacao.execute(t -> registrarSemEnvio(comando, username)));
        return verAtencao ? resultado : resultado.semAtencao();
    }

    private ResultadoContatos registrarSemEnvio(RegistrarContatos comando, String username) {
        Gravado gravado = gravar(comando, username, null);
        if (gravado == null) {
            return respostaDoOutro(comando.chave());
        }
        contatos.fecharEnvio(comando.chave(), gravado.resultado());
        return gravado.resultado();
    }

    /**
     * Grava os contatos, envia e tira os que falharam. Gravar antes garante que a queda no meio não leve a uma segunda
     * mensagem: a chave fica em {@code SEND_IN_PROGRESS}.
     */
    private ResultadoContatos enviar(RegistrarContatos comando, String username) {
        ModeloMensagem modelo = config.ler().modelo(comando.oportunidade());
        if (modelo == null || modelo.templateMeta() == null) {
            throw new ContatoException(Motivo.TEMPLATE_NOT_CONFIGURED);
        }
        WhatsappCredentials credenciais = whatsapp.credenciais();
        Gravado gravado = transacao.execute(t -> gravar(comando, username, modelo));
        if (gravado == null) {
            return respostaDoOutro(comando.chave());
        }
        Set<Long> falhas = whatsapp.enviar(credenciais, modelo, gravado.envios());
        return transacao.execute(t -> {
            ResultadoContatos resultado = semFalhas(gravado.resultado(), falhas);
            contatos.fecharEnvio(comando.chave(), resultado);
            return resultado;
        });
    }

    private ResultadoContatos respostaDoOutro(String chave) {
        return contatos.resposta(chave).orElseThrow(() -> new ContatoException(Motivo.SEND_IN_PROGRESS));
    }

    /**
     * @param modelo para montar as mensagens; nulo quando não há envio
     * @return nulo se a chave já foi usada
     */
    private Gravado gravar(RegistrarContatos comando, String username, ModeloMensagem modelo) {
        Instant agora = clock.instant().truncatedTo(ChronoUnit.MICROS);
        if (!contatos.abrirEnvio(comando.chave(), username, agora)) {
            return null;
        }
        PresenteAniversario presente = comando.presente() ? config.ler().presente() : null;
        if (presente != null && !presente.ativo()) {
            throw new ContatoException(Motivo.GIFT_NOT_AVAILABLE);
        }
        Set<Long> ids = new LinkedHashSet<>(comando.customerIds());
        Map<Long, Customer> clientes = customers.findByIds(ids).stream().filter(c -> !c.isAnonymized())
                .collect(Collectors.toMap(Customer::id, Function.identity()));
        Set<Long> deOlho = atencao.foraDeCampanhas();
        List<ContatoIgnorado> ignorados = new ArrayList<>();
        // Por id: dois lotes com os mesmos clientes travam as linhas na mesma ordem.
        Map<Long, Customer> aceitos = new TreeMap<>();
        for (Long id : ids) {
            ContatoIgnorado.Motivo motivo = impedimento(clientes.get(id), deOlho, comando.canal());
            if (motivo == null) {
                aceitos.put(id, clientes.get(id));
            } else {
                ignorados.add(new ContatoIgnorado(id, motivo));
            }
        }

        // Todos os presentes antes dos contatos: o presente trava o cliente, e o contato já prende a linha dele.
        Map<Long, Presente> presentes = new HashMap<>();
        if (presente != null) {
            aceitos.values().forEach(c -> presentes.put(c.id(), presentear(c, presente, agora)));
        }
        Instant retornoAte = RetornoContatoService.prazo(systemConfig, agora);
        Map<Long, ContatoRegistrado> registrados = new HashMap<>();
        for (Long id : aceitos.keySet()) {
            Presente p = presentes.getOrDefault(id, Presente.NENHUM);
            Long contatoId = contatos.inserir(ContatoCliente.novo(id, comando.oportunidade().codigo(), comando.canal(),
                    username, agora, retornoAte).comPresente(p.entryId()));
            registrados.put(id, new ContatoRegistrado(id, contatoId, p.situacao()));
        }
        return new Gravado(new ResultadoContatos(
                ids.stream().map(registrados::get).filter(Objects::nonNull).toList(), ignorados),
                modelo == null ? List.of() : whatsapp.preparar(modelo, aceitos.values(), agora));
    }

    private record Presente(PresenteAniversario.Situacao situacao, Long entryId) {
        static final Presente NENHUM = new Presente(null, null);
    }

    private Presente presentear(Customer cliente, PresenteAniversario presente, Instant agora) {
        if (!cliente.isOfficiallyRegistered()) {
            return new Presente(Situacao.SEM_CPF, null);
        }
        Integer ano = PresenteAniversario.anoDoPresente(cliente.aniversario(),
                LocalDate.ofInstant(agora, PadraoDeCompra.ZONA_LOJA));
        if (ano == null) {
            return new Presente(Situacao.FORA_DA_DATA, null);
        }
        contatos.travarCliente(cliente.id());
        if (contatos.recebeuPresente(cliente.id(), ano)) {
            return new Presente(Situacao.JA_RECEBEU, null);
        }
        Long entryId = cashback.concederPresente(cliente.id(), presente.valor(), presente.validadeDias()).id();
        contatos.registrarPresente(cliente.id(), ano, entryId, agora);
        return new Presente(Situacao.CONCEDIDO, entryId);
    }

    private ResultadoContatos semFalhas(ResultadoContatos r, Set<Long> falhas) {
        if (falhas.isEmpty()) {
            return r;
        }
        List<ContatoRegistrado> registrados = new ArrayList<>();
        List<ContatoIgnorado> ignorados = new ArrayList<>(r.ignorados());
        for (ContatoRegistrado c : r.registrados()) {
            if (!falhas.contains(c.customerId())) {
                registrados.add(c);
                continue;
            }
            ignorados.add(new ContatoIgnorado(c.customerId(), ContatoIgnorado.Motivo.FALHA_ENVIO));
            contatos.buscar(c.contatoId()).ifPresent(contato -> {
                contatos.remover(contato.id());
                estornarPresente(contato);
            });
        }
        return new ResultadoContatos(registrados, ignorados);
    }

    /** Presente já usado fica com o cliente, e o ano dele continua gasto. */
    private void estornarPresente(ContatoCliente contato) {
        if (contato.presenteEntryId() != null && cashback.estornarPresente(contato.presenteEntryId())) {
            contatos.liberarPresente(contato.presenteEntryId());
        }
    }

    /** @return nulo quando a mensagem pode ir */
    private static ContatoIgnorado.Motivo impedimento(Customer cliente, Set<Long> deOlho, CanalContato canal) {
        if (cliente == null) {
            return ContatoIgnorado.Motivo.NAO_ENCONTRADO;
        }
        if (!cliente.aceitaMensagens()) {
            return ContatoIgnorado.Motivo.OPT_OUT;
        }
        if (deOlho.contains(cliente.id())) {
            return ContatoIgnorado.Motivo.DE_OLHO;
        }
        // O texto copiado pode ir por outro lugar (Instagram, e-mail): não depende do telefone.
        return canal != CanalContato.COPIADO
                && AutomationDispatchService.toWhatsAppNumber(cliente.contato()) == null
                ? ContatoIgnorado.Motivo.SEM_TELEFONE : null;
    }

    @Override
    @Transactional
    public void desfazer(Long contatoId) {
        ContatoCliente contato = buscar(contatoId);
        if (contato.desfeitoEm() != null) {
            return;
        }
        if (contato.canal() == CanalContato.AUTOMACAO) {
            throw new ContatoException(Motivo.CONTACT_NOT_UNDOABLE);
        }
        Instant agora = clock.instant().truncatedTo(ChronoUnit.MICROS);
        if (contato.enviadoEm().plus(PRAZO_PARA_DESFAZER).isBefore(agora)) {
            throw new ContatoException(Motivo.CONTACT_UNDO_EXPIRED);
        }
        // O recálculo da venda sai depois do commit dela: pode ainda não ter passado por aqui.
        retorno.recalcular(contato.customerId());
        if (buscar(contatoId).voltouEm() != null) {
            throw new ContatoException(Motivo.CONTACT_HAS_RETURN);
        }
        contatos.desfazer(contatoId, agora);
        estornarPresente(contato);
    }

    private ContatoCliente buscar(Long contatoId) {
        return contatos.buscar(contatoId).orElseThrow(() -> new ContatoException(Motivo.CONTACT_NOT_FOUND));
    }
}
