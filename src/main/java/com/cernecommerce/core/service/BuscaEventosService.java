package com.cernecommerce.core.service;

import com.cernecommerce.core.domain.exception.estoque.InvalidCatalogFilterException;
import com.cernecommerce.core.domain.model.auth.User;
import com.cernecommerce.core.domain.model.estoque.busca.EventoBusca;
import com.cernecommerce.core.domain.model.estoque.busca.Sinonimos;
import com.cernecommerce.core.domain.model.estoque.busca.TelaBusca;
import com.cernecommerce.core.domain.model.estoque.busca.TermoSemResultado;
import com.cernecommerce.core.domain.model.estoque.busca.TipoEventoBusca;
import com.cernecommerce.core.ports.in.BuscaEventosUseCase;
import com.cernecommerce.core.ports.out.estoque.BuscaAchaQuery;
import com.cernecommerce.core.ports.out.estoque.EventoBuscaRepository;
import com.cernecommerce.core.ports.out.estoque.SinonimoBuscaRepository;
import com.cernecommerce.core.ports.out.user.UserRepository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Registro de buscas e relatório de termos sem resultado (PROMPT_BACKEND_BUSCA_PRODUTOS §6, fatia E).
 *
 * <p>O limite de eventos por usuário é por minuto do relógio e em memória: é só uma trava contra rajada, e
 * descartar a mais nunca muda nada para a tela.</p>
 */
public class BuscaEventosService implements BuscaEventosUseCase {

    static final ZoneId ZONA_LOJA = ZoneId.of("America/Sao_Paulo");
    static final int DIAS_PADRAO = 30;

    private final EventoBuscaRepository eventos;
    private final SinonimoBuscaRepository sinonimos;
    private final BuscaAchaQuery achaQuery;
    private final UserRepository users;
    private final Clock clock;
    private final Map<String, long[]> janelaPorUsuario = new ConcurrentHashMap<>();

    public BuscaEventosService(EventoBuscaRepository eventos, SinonimoBuscaRepository sinonimos,
            BuscaAchaQuery achaQuery, UserRepository users, Clock clock) {
        this.eventos = eventos;
        this.sinonimos = sinonimos;
        this.achaQuery = achaQuery;
        this.users = users;
        this.clock = clock;
    }

    @Override
    @Transactional
    public boolean registrar(String termo, TelaBusca tela, TipoEventoBusca tipo, Integer resultados, String sku,
            String username) {
        Instant agora = clock.instant();
        // A conferência do termo vem antes do limite: termo descartado não gasta a cota do minuto.
        Optional<EventoBusca> evento = EventoBusca.registravel(termo, tela, tipo, resultados, sku, null, agora);
        if (evento.isEmpty() || !dentroDoLimite(username, agora)) {
            return false;
        }
        Long usuarioId = username == null ? null : users.findByUsername(username).map(User::getId).orElse(null);
        EventoBusca e = evento.get();
        eventos.save(new EventoBusca(e.termo(), e.termoNorm(), e.tela(), e.tipo(), e.resultados(), e.skuClicado(),
                usuarioId, e.criadoEm()));
        return true;
    }

    /** Janela fixa por minuto: {minuto, contagem}. */
    boolean dentroDoLimite(String username, Instant agora) {
        long minuto = agora.getEpochSecond() / 60;
        long[] janela = janelaPorUsuario.compute(username == null ? "" : username, (k, atual) -> {
            if (atual == null || atual[0] != minuto) {
                return new long[] {minuto, 1};
            }
            atual[1]++;
            return atual;
        });
        return janela[1] <= LIMITE_POR_MINUTO;
    }

    @Override
    @Transactional(readOnly = true)
    public List<TermoSemResultado> semResultado(LocalDate de, LocalDate ate, TelaBusca tela, int limite) {
        LocalDate fim = ate != null ? ate : LocalDate.now(clock.withZone(ZONA_LOJA));
        LocalDate inicio = de != null ? de : fim.minusDays(DIAS_PADRAO - 1L);
        if (fim.isBefore(inicio)) {
            throw new InvalidCatalogFilterException("ate", "vem antes de de");
        }
        List<TermoSemResultado> linhas = eventos.agrupar(inicio.atStartOfDay(ZONA_LOJA).toInstant(),
                fim.plusDays(1).atStartOfDay(ZONA_LOJA).toInstant(), tela, limite);
        if (linhas.isEmpty()) {
            return linhas;
        }
        // Uma consulta para os sinônimos de todos os termos (e das palavras e raízes deles); depois, uma busca
        // exata por termo, só para saber se acha.
        Set<String> chaves = new LinkedHashSet<>();
        for (TermoSemResultado l : linhas) {
            chaves.add(l.termoNorm());
            chaves.addAll(Sinonimos.chavesDe(l.termoNorm()));
        }
        Map<String, List<String>> expansoes = sinonimos.expansoes(chaves);
        Sinonimos s = new Sinonimos(expansoes);
        List<TermoSemResultado> out = new ArrayList<>(linhas.size());
        for (TermoSemResultado l : linhas) {
            out.add(l.com(expansoes.containsKey(l.termoNorm()), achaQuery.acha(l.termoNorm(), s)));
        }
        return out;
    }

    @Override
    @Transactional
    public long aplicarRetencao(int dias) {
        return eventos.deleteOlderThan(clock.instant().minus(dias, ChronoUnit.DAYS));
    }
}
