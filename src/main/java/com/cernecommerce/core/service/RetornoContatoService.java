package com.cernecommerce.core.service;

import com.cernecommerce.core.domain.model.crm.CalculadoraRetorno;
import com.cernecommerce.core.domain.model.crm.CanalContato;
import com.cernecommerce.core.domain.model.crm.ContatoCliente;
import com.cernecommerce.core.ports.in.RetornoContatoUseCase;
import com.cernecommerce.core.ports.out.SystemConfigPort;
import com.cernecommerce.core.ports.out.crm.ContatoRepository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

/** Ver {@link RetornoContatoUseCase}. */
@Transactional
public class RetornoContatoService implements RetornoContatoUseCase {

    private static final Duration REVISAO = Duration.ofDays(60);

    private final ContatoRepository contatos;
    private final SystemConfigPort systemConfig;
    private final Clock clock;

    public RetornoContatoService(ContatoRepository contatos, SystemConfigPort systemConfig, Clock clock) {
        this.contatos = contatos;
        this.systemConfig = systemConfig;
        this.clock = clock;
    }

    @Override
    public void recalcular(Long customerId) {
        List<ContatoCliente> doCliente = contatos.travarDoCliente(customerId);
        if (doCliente.isEmpty()) {
            return;
        }
        Instant desde = doCliente.stream().map(ContatoCliente::enviadoEm).min(Instant::compareTo).orElseThrow();
        contatos.gravarRetornos(doCliente, CalculadoraRetorno.calcular(doCliente, contatos.compras(customerId, desde),
                contatos.pagamentosDeMarcado(customerId, desde)));
    }

    @Override
    public int recalcularRecentes() {
        List<Long> clientes = contatos.clientesContatadosDesde(clock.instant().minus(REVISAO));
        clientes.forEach(this::recalcular);
        return clientes.size();
    }

    @Override
    public void registrarAutomacao(Long customerId) {
        Instant agora = clock.instant().truncatedTo(ChronoUnit.MICROS);
        contatos.inserir(ContatoCliente.novo(customerId, null, CanalContato.AUTOMACAO, null, agora,
                prazo(systemConfig, agora)));
    }

    /** Até quando uma compra conta como retorno de um contato feito agora. */
    static Instant prazo(SystemConfigPort systemConfig, Instant agora) {
        return agora.plus(Duration.ofDays(OportunidadeConfigService.limites(systemConfig).retornoDias()));
    }
}
