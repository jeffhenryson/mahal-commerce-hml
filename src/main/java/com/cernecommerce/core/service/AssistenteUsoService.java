package com.cernecommerce.core.service;

import com.cernecommerce.core.domain.exception.assistente.AssistenteLimiteMensalException;
import com.cernecommerce.core.domain.model.assistente.FeedbackRegistro;
import com.cernecommerce.core.domain.model.assistente.NotaFeedback;
import com.cernecommerce.core.domain.model.assistente.PrecoTokens;
import com.cernecommerce.core.domain.model.assistente.RegistroUso;
import com.cernecommerce.core.domain.model.assistente.UsoConversa;
import com.cernecommerce.core.domain.model.assistente.UsoMensal;
import com.cernecommerce.core.domain.model.assistente.UsoProprio;
import com.cernecommerce.core.domain.model.assistente.UsoTokens;
import com.cernecommerce.core.ports.in.AssistantIntegrationUseCase;
import com.cernecommerce.core.ports.in.AssistenteUsoUseCase;
import com.cernecommerce.core.ports.out.assistente.AssistenteUsoPort;
import com.cernecommerce.core.ports.out.assistente.AssistenteUsoPort.UsoAgrupado;
import com.cernecommerce.core.ports.out.assistente.AssistenteUsoPort.UsoTurno;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

/**
 * Tokens por turno, limite mensal (em {@code system_config}, pela integração) e relatórios, sobre o registro de
 * uso que não se apaga com a conversa (V246). O mês é o do fuso da loja.
 *
 * <p>Preço: o do modelo ({@code assistente.preco.modelo.<id>.*}) vale antes do do provedor
 * ({@code assistente.preco.<provedor>.*}). Sem preço para algum modelo usado, o custo fica nulo: um número
 * parcial seria lido como total.</p>
 */
public class AssistenteUsoService implements AssistenteUsoUseCase {

    private final AssistenteUsoPort port;
    private final AssistantIntegrationUseCase integracao;
    private final Map<String, PrecoTokens> precosProvedor;
    private final Function<String, Optional<PrecoTokens>> precoModelo;
    private final String moeda;
    private final Clock clock;
    private final ZoneId fuso;

    public AssistenteUsoService(AssistenteUsoPort port, AssistantIntegrationUseCase integracao,
            Map<String, PrecoTokens> precosProvedor, Function<String, Optional<PrecoTokens>> precoModelo,
            String moeda, Clock clock, ZoneId fuso) {
        this.port = port;
        this.integracao = integracao;
        this.precosProvedor = Map.copyOf(precosProvedor);
        this.precoModelo = precoModelo;
        this.moeda = moeda;
        this.clock = clock;
        this.fuso = fuso;
    }

    @Override
    public void registrar(RegistroUso registro) {
        if (registro != null && registro.uso() != null && !registro.uso().vazio()) {
            port.registrar(registro, clock.instant());
        }
    }

    @Override
    public void exigirDentroDoLimite() {
        Long limite = integracao.monthlyTokenLimit().orElse(null);
        if (limite == null) {
            return;
        }
        YearMonth mes = YearMonth.now(clock.withZone(fuso));
        long usados = port.tokensNoLimite(inicio(mes), inicio(mes.plusMonths(1)));
        if (usados >= limite) {
            throw new AssistenteLimiteMensalException("O assistente atingiu o limite mensal de uso da loja. "
                    + "Um administrador pode aumentá-lo em Configurações › Integrações.");
        }
    }

    @Override
    public UsoMensal usoDoMes(YearMonth mes) {
        Instant de = inicio(mes);
        Instant ate = inicio(mes.plusMonths(1));
        // Uma linha por usuário, provedor e modelo: soma por usuário; custo só se todo modelo usado tem preço.
        Map<String, Long> respostas = new LinkedHashMap<>();
        Map<String, UsoTokens> usos = new LinkedHashMap<>();
        Map<String, BigDecimal> custos = new LinkedHashMap<>();
        Set<String> semPreco = new HashSet<>();
        for (UsoAgrupado linha : port.usoPorUsuario(de, ate)) {
            String u = linha.username();
            respostas.merge(u, linha.respostas(), Long::sum);
            usos.merge(u, linha.uso(), UsoTokens::mais);
            PrecoTokens preco = preco(linha.provedor(), linha.modelo());
            if (preco == null) {
                semPreco.add(u);
            } else {
                custos.merge(u, preco.custo(linha.uso()), BigDecimal::add);
            }
        }
        List<UsoMensal.PorUsuario> usuarios = new ArrayList<>();
        UsoTokens total = UsoTokens.ZERO;
        BigDecimal custoTotal = BigDecimal.ZERO;
        for (String u : respostas.keySet()) {
            BigDecimal custo = custos.getOrDefault(u, BigDecimal.ZERO);
            usuarios.add(new UsoMensal.PorUsuario(u, respostas.get(u), usos.get(u),
                    semPreco.contains(u) ? null : custo));
            total = total.mais(usos.get(u));
            custoTotal = custoTotal.add(custo);
        }
        usuarios.sort(Comparator.comparingLong((UsoMensal.PorUsuario u) -> u.uso().contaNoLimite()).reversed());
        return new UsoMensal(mes, integracao.monthlyTokenLimit().orElse(null), total.contaNoLimite(), total,
                semPreco.isEmpty() ? custoTotal : null, moeda, usuarios);
    }

    @Override
    public UsoConversa usoDaConversa(String conversaId, boolean comCusto) {
        List<UsoTurno> turnos = port.usoDaConversa(conversaId);
        if (turnos.isEmpty()) {
            return UsoConversa.VAZIO;
        }
        UsoTokens total = UsoTokens.ZERO;
        Map<String, UsoTokens> porMensagem = new LinkedHashMap<>();
        BigDecimal custo = comCusto ? BigDecimal.ZERO : null;
        for (UsoTurno t : turnos) {
            total = total.mais(t.uso());
            if (t.mensagemId() != null) {
                porMensagem.merge(t.mensagemId(), t.uso(), UsoTokens::mais);
            }
            custo = somarCusto(custo, t.provedor(), t.modelo(), t.uso());
        }
        return new UsoConversa(turnos.size(), total, custo, custo == null ? null : moeda, porMensagem);
    }

    @Override
    public UsoProprio usoDoUsuario(String username, YearMonth mes, boolean comCusto) {
        long respostas = 0;
        UsoTokens total = UsoTokens.ZERO;
        BigDecimal custo = comCusto ? BigDecimal.ZERO : null;
        for (UsoAgrupado linha : port.usoDoUsuario(username, inicio(mes), inicio(mes.plusMonths(1)))) {
            respostas += linha.respostas();
            total = total.mais(linha.uso());
            custo = somarCusto(custo, linha.provedor(), linha.modelo(), linha.uso());
        }
        return new UsoProprio(mes, respostas, total, custo, custo == null ? null : moeda);
    }

    @Override
    public int aplicarRetencao(int dias) {
        return port.excluirAntesDe(clock.instant().minus(dias, ChronoUnit.DAYS));
    }

    @Override
    public List<FeedbackRegistro> feedbacks(NotaFeedback nota, int limite) {
        return port.feedbacks(nota, Math.max(1, Math.min(limite, 200)));
    }

    /** Nulo continua nulo: um modelo sem preço torna o total desconhecido. */
    private BigDecimal somarCusto(BigDecimal acumulado, String provedor, String modelo, UsoTokens uso) {
        if (acumulado == null) {
            return null;
        }
        PrecoTokens preco = preco(provedor, modelo);
        return preco == null ? null : acumulado.add(preco.custo(uso));
    }

    private PrecoTokens preco(String provedor, String modelo) {
        if (modelo != null) {
            Optional<PrecoTokens> doModelo = precoModelo.apply(modelo);
            if (doModelo.isPresent()) {
                return doModelo.get();
            }
        }
        return provedor == null ? null : precosProvedor.get(provedor);
    }

    private Instant inicio(YearMonth mes) {
        return mes.atDay(1).atStartOfDay(fuso).toInstant();
    }
}
