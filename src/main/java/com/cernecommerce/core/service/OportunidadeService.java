package com.cernecommerce.core.service;

import com.cernecommerce.core.domain.model.crm.CustomerFilter;
import com.cernecommerce.core.domain.model.crm.DetectorDuplicados;
import com.cernecommerce.core.domain.model.crm.Oportunidade;
import com.cernecommerce.core.domain.model.crm.PainelOportunidades;
import com.cernecommerce.core.domain.model.crm.PainelOportunidades.CadastroIncompleto;
import com.cernecommerce.core.domain.model.crm.PainelOportunidades.CartaoOportunidade;
import com.cernecommerce.core.ports.in.OportunidadeUseCase;
import com.cernecommerce.core.ports.out.SystemConfigPort;
import com.cernecommerce.core.ports.out.crm.ClienteListaQuery;
import com.cernecommerce.core.ports.out.crm.OportunidadesQuery;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/** Ver {@link OportunidadeUseCase}. */
public class OportunidadeService implements OportunidadeUseCase {

    private record Guardado(Instant em, PainelOportunidades painel) {
    }

    private final OportunidadesQuery oportunidades;
    private final ClienteListaQuery clienteLista;
    private final SegmentoSalvoService.BuscaClientes busca;
    private final Clock clock;
    private final Duration validade;
    /** O painel completo: o que cada um pode ver é tirado na saída. */
    private volatile Guardado guardado;

    public OportunidadeService(OportunidadesQuery oportunidades, ClienteListaQuery clienteLista,
            SystemConfigPort systemConfig, Clock clock, Duration validade) {
        this.oportunidades = oportunidades;
        this.clienteLista = clienteLista;
        this.busca = new SegmentoSalvoService.BuscaClientes(clienteLista, systemConfig);
        this.clock = clock;
        this.validade = validade;
    }

    @Override
    @Transactional(readOnly = true)
    public PainelOportunidades painel(boolean verFiado, boolean verCashback) {
        PainelOportunidades painel = completo();
        if (!verFiado) {
            painel = painel.sem(Oportunidade.FIADO_VENCIDO);
        }
        return verCashback ? painel : painel.sem(Oportunidade.CASHBACK_PARADO);
    }

    @Override
    public void esquecer() {
        guardado = null;
    }

    private PainelOportunidades completo() {
        Instant agora = clock.instant();
        Guardado atual = guardado;
        if (atual != null && agora.isBefore(atual.em().plus(validade))) {
            return atual.painel();
        }
        OportunidadesQuery.Cartoes cartoes = oportunidades.cartoes(
                busca.consultaDeOportunidades(CustomerFilter.searchOnly(null)));
        OportunidadesQuery.SemDados semDados = oportunidades.semDados();
        long nunca = cartoes.cartoes().stream()
                .filter(c -> c.oportunidade().equals(Oportunidade.NUNCA_COMPRARAM.codigo()))
                .mapToLong(CartaoOportunidade::quantidade).sum();
        PainelOportunidades novo = new PainelOportunidades(cartoes.contadorMenu(), cartoes.cartoes(),
                new CadastroIncompleto(semDados.semAniversario(), nunca,
                        DetectorDuplicados.detectar(clienteLista.identidades()).size(), semDados.semTelefone()));
        guardado = new Guardado(agora, novo);
        return novo;
    }
}
