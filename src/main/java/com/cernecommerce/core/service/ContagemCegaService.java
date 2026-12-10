package com.cernecommerce.core.service;

import com.cernecommerce.core.domain.event.AuditEvent;
import com.cernecommerce.core.domain.event.AuditEvent.EventType;
import com.cernecommerce.core.domain.exception.estoque.CountItemAlreadyApprovedException;
import com.cernecommerce.core.domain.exception.estoque.CountItemNotInScopeException;
import com.cernecommerce.core.domain.exception.estoque.EmptyCountScopeException;
import com.cernecommerce.core.domain.exception.estoque.InvalidCountDecisionException;
import com.cernecommerce.core.domain.exception.estoque.StockCountCancelForbiddenException;
import com.cernecommerce.core.domain.exception.estoque.StockCountNotFoundException;
import com.cernecommerce.core.domain.exception.estoque.StockCountScopeOverlapException;
import com.cernecommerce.core.domain.exception.estoque.WarehouseNotFoundException;
import com.cernecommerce.core.domain.model.estoque.MovementType;
import com.cernecommerce.core.domain.model.estoque.SkuPackaging;
import com.cernecommerce.core.domain.model.estoque.StockBalance;
import com.cernecommerce.core.domain.model.estoque.StockCount;
import com.cernecommerce.core.domain.model.estoque.StockMovementOrigin;
import com.cernecommerce.core.domain.model.estoque.StockMovementOriginContext;
import com.cernecommerce.core.domain.model.estoque.StockMovementOriginType;
import com.cernecommerce.core.domain.model.estoque.Warehouse;
import com.cernecommerce.core.domain.model.estoque.caixa.BoxComposition;
import com.cernecommerce.core.domain.model.estoque.caixa.BoxSummary;
import com.cernecommerce.core.domain.model.estoque.caixa.StockBox;
import com.cernecommerce.core.domain.model.estoque.caixa.StockBoxStatus;
import com.cernecommerce.core.domain.model.estoque.contagem.CigarroDoItem;
import com.cernecommerce.core.domain.model.estoque.contagem.ContagemCega;
import com.cernecommerce.core.domain.model.estoque.contagem.DecisaoContagem;
import com.cernecommerce.core.domain.model.estoque.contagem.DecisaoDoItem;
import com.cernecommerce.core.domain.model.estoque.contagem.DiferencaItem;
import com.cernecommerce.core.domain.model.estoque.contagem.EscopoContagem;
import com.cernecommerce.core.domain.model.estoque.contagem.EsperadoNoMomento;
import com.cernecommerce.core.domain.model.estoque.contagem.FilaContagem;
import com.cernecommerce.core.domain.model.estoque.contagem.ItemContagem;
import com.cernecommerce.core.domain.model.estoque.contagem.NivelCigarro;
import com.cernecommerce.core.domain.model.estoque.contagem.ResultadoContagem;
import com.cernecommerce.core.domain.model.estoque.contagem.TipoItemContagem;
import com.cernecommerce.core.domain.model.estoque.contagem.ValoresContados;
import com.cernecommerce.core.domain.model.loja.DiaComercial;
import com.cernecommerce.core.ports.in.ContagemCegaUseCase;
import com.cernecommerce.core.ports.in.EstoqueUseCase;
import com.cernecommerce.core.ports.out.estoque.ContagemCegaRepository;
import com.cernecommerce.core.ports.out.estoque.ContagemCegaRepository.LinhaFoto;
import com.cernecommerce.core.ports.out.estoque.ContagemCegaRepository.PrecoDaFoto;
import com.cernecommerce.core.ports.out.estoque.ContagemCegaRepository.ProdutoDoItem;
import com.cernecommerce.core.ports.out.estoque.ContagemCegaRepository.SaidaDeVenda;
import com.cernecommerce.core.ports.out.estoque.ContagemCegaRepository.SkuContavel;
import com.cernecommerce.core.ports.out.estoque.EstoqueConfigRepository;
import com.cernecommerce.core.ports.out.estoque.SkuPackagingRepository;
import com.cernecommerce.core.ports.out.estoque.StockBalanceRepository;
import com.cernecommerce.core.ports.out.estoque.StockBoxRepository;
import com.cernecommerce.core.ports.out.estoque.StockCountRepository;
import com.cernecommerce.core.ports.out.estoque.WarehouseRepository;
import com.cernecommerce.core.ports.out.event.AuditEventPublisherPort;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Contagem cega (PROMPT_BACKEND_CAIXAS_CONTAGEM §2): fatia B (até o envio), C (cigarro por modelo, revisão e
 * aprovação com efeito nas caixas) e D (totais para o dashboard e última contagem por categoria).
 */
public class ContagemCegaService implements ContagemCegaUseCase {

    /** Janela antes da foto nos movimentos da revisão (§2.3). */
    private static final Duration ANTES_DA_FOTO = Duration.ofDays(7);

    private final ContagemCegaRepository repo;
    private final StockCountRepository counts;
    private final WarehouseRepository warehouses;
    private final StockBalanceRepository balances;
    private final StockBoxRepository boxes;
    private final EstoqueConfigRepository config;
    private final AuditEventPublisherPort audit;
    private final Clock clock;
    private final EstoqueUseCase estoque;
    private final SkuPackagingRepository packaging;

    public ContagemCegaService(ContagemCegaRepository repo, StockCountRepository counts,
            WarehouseRepository warehouses, StockBalanceRepository balances, StockBoxRepository boxes,
            EstoqueConfigRepository config, AuditEventPublisherPort audit, Clock clock, EstoqueUseCase estoque,
            SkuPackagingRepository packaging) {
        this.repo = repo;
        this.counts = counts;
        this.warehouses = warehouses;
        this.balances = balances;
        this.boxes = boxes;
        this.config = config;
        this.audit = audit;
        this.clock = clock;
        this.estoque = estoque;
        this.packaging = packaging;
    }

    // ── Abertura ──────────────────────────────────────────────────────────────────────────────

    @Override
    @Transactional
    public ContagemCega iniciar(String warehouseCode, EscopoContagem escopo, boolean split, String username) {
        Warehouse wh = warehouses.findByCode(warehouseCode)
                .orElseThrow(() -> new WarehouseNotFoundException(warehouseCode));
        EscopoContagem e = escopo == null ? EscopoContagem.TUDO : escopo;
        List<SkuContavel> skus = repo.contaveis(wh.id(), e);
        if (e.onlyLastDiff()) {
            Set<String> comDiferenca = repo.comDiferencaNaUltima(wh.id());
            skus = skus.stream().filter(s -> comDiferenca.contains(s.sku())).toList();
        }
        if (skus.isEmpty()) {
            throw new EmptyCountScopeException();
        }
        List<String> codigos = skus.stream().map(SkuContavel::sku).toList();
        repo.sobreposicao(wh.id(), codigos).ifPresent(o -> {
            throw new StockCountScopeOverlapException(o.countId(), o.displayNumber());
        });

        Instant agora = clock.instant();
        Long id = counts.save(StockCount.open(wh.id(), username)).id();
        repo.marcarCega(id, e, split, agora);

        List<String> comCaixas = skus.stream().filter(SkuContavel::caixas).map(SkuContavel::sku).toList();
        Map<String, List<StockBox>> caixasPorSku = comCaixas.isEmpty() ? Map.of()
                : boxes.findActiveBySkus(comCaixas, wh.id()).stream().collect(Collectors.groupingBy(StockBox::sku));
        List<LinhaFoto> foto = new ArrayList<>();
        for (SkuContavel s : skus) {
            BigDecimal q = s.quantity() == null ? BigDecimal.ZERO : s.quantity();
            Integer fechadas = null;
            Integer unidadesFechadas = null;
            Integer unidadesAbertas = null;
            BigDecimal soltas = null;
            if (s.caixas()) {
                List<StockBox> cx = caixasPorSku.getOrDefault(s.sku(), List.of());
                BoxSummary r = BoxSummary.de(q, cx);
                fechadas = r.closed();
                unidadesFechadas = r.closedUnits();
                unidadesAbertas = r.open().stream().mapToInt(BoxSummary.Open::remaining).sum();
                soltas = r.loose();
            }
            foto.add(new LinhaFoto(s.sku(), q, fechadas, unidadesFechadas, unidadesAbertas, soltas, s.unitCost(),
                    s.salePrice(), s.categoryId(), s.brandId(), s.sortKey()));
        }
        List<ItemContagem> itens = itensDoEscopo(skus);
        repo.gravarFoto(id, foto);
        repo.criarItens(id, itens);

        Map<String, Object> det = new HashMap<>();
        det.put("stockCountId", id);
        det.put("warehouseCode", warehouseCode);
        det.put("blind", true);
        det.put("itemCount", itens.size());
        det.put("categories", e.categories());
        det.put("brands", e.brands());
        det.put("onlyLastDiff", e.onlyLastDiff());
        det.put("split", split);
        audit.publish(AuditEvent.of(EventType.STOCK_COUNT_OPENED, username, det));
        return exigir(id);
    }

    /**
     * Um item por SKU, e um por modelo no cigarro (§2.2): a cadeia de embalagem (EST-F032) que começa num SKU sem
     * filho vira um item {@code CIGARRO} com os níveis do escopo (UNIDADE, MACO, CARTEIRA, de baixo para cima),
     * quando ao menos dois deles estão no escopo. O {@code sku} do item é o nível mais baixo presente.
     */
    private List<ItemContagem> itensDoEscopo(List<SkuContavel> skus) {
        Map<String, SkuContavel> porSku = new LinkedHashMap<>();
        skus.forEach(s -> porSku.put(s.sku(), s));
        List<SkuPackaging> ligacoes = packaging == null ? List.of() : packaging.findAll();
        Map<String, SkuPackaging> porFilho = new HashMap<>();
        Set<String> pais = new HashSet<>();
        for (SkuPackaging l : ligacoes) {
            porFilho.put(l.childSku(), l);
            pais.add(l.parentSku());
        }
        Set<String> usados = new HashSet<>();
        Map<String, ItemContagem> cigarros = new HashMap<>();
        for (String folha : porFilho.keySet()) {
            if (pais.contains(folha)) {
                continue;
            }
            Map<NivelCigarro, String> niveis = new EnumMap<>(NivelCigarro.class);
            Map<NivelCigarro, Integer> fatores = new EnumMap<>(NivelCigarro.class);
            String atual = folha;
            int fator = 1;
            for (int altura = 0; atual != null; altura++) {
                Optional<NivelCigarro> nivel = NivelCigarro.daAltura(altura);
                if (nivel.isEmpty()) {
                    break;
                }
                if (porSku.containsKey(atual) && !porSku.get(atual).caixas()) {
                    niveis.put(nivel.get(), atual);
                    fatores.put(nivel.get(), fator);
                }
                SkuPackaging l = porFilho.get(atual);
                if (l == null) {
                    break;
                }
                fator *= l.unitsPerParent();
                atual = l.parentSku();
            }
            if (niveis.size() < 2) {
                continue;
            }
            String base = niveis.containsKey(NivelCigarro.UNIDADE) ? niveis.get(NivelCigarro.UNIDADE)
                    : niveis.containsKey(NivelCigarro.MACO) ? niveis.get(NivelCigarro.MACO)
                    : niveis.get(NivelCigarro.CARTEIRA);
            SkuContavel s = porSku.get(base);
            cigarros.put(base, ItemContagem.pendenteCigarro(base, CigarroDoItem.niveis(niveis, fatores),
                    s.categoryId(), s.sortKey()));
            usados.addAll(niveis.values());
        }
        List<ItemContagem> itens = new ArrayList<>();
        for (SkuContavel s : skus) {
            if (cigarros.containsKey(s.sku())) {
                itens.add(cigarros.get(s.sku()));
            } else if (!usados.contains(s.sku())) {
                itens.add(ItemContagem.pendente(s.sku(),
                        s.caixas() ? TipoItemContagem.CAIXAS : TipoItemContagem.UNIDADES, s.categoryId(),
                        s.sortKey()));
            }
        }
        return itens;
    }

    // ── Cabeçalho e fila ──────────────────────────────────────────────────────────────────────

    @Override
    @Transactional(readOnly = true)
    public Optional<ContagemCega> cabecalho(Long id) {
        return repo.buscar(id);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, ContagemCega> cabecalhos(Collection<Long> ids) {
        return ids == null || ids.isEmpty() ? Map.of() : repo.buscar(ids);
    }

    @Override
    @Transactional
    public ContagemCega atribuir(Long id, List<Long> categories, String username) {
        ContagemCega c = exigir(id).atribuir(username, categories == null ? List.of() : categories);
        repo.salvar(c, clock.instant());
        audit.publish(AuditEvent.of(EventType.STOCK_COUNT_ASSIGNED, username,
                Map.of("stockCountId", id, "categories", c.categoriasDe(username))));
        return c;
    }

    @Override
    @Transactional(readOnly = true)
    public Progresso progresso(Long id) {
        exigir(id);
        List<ItemContagem> itens = repo.itens(id);
        Map<Long, String> nomes = repo.nomesDasCategorias(itens.stream().map(ItemContagem::categoryId)
                .filter(Objects::nonNull).collect(Collectors.toSet()));
        Map<Long, int[]> porCat = new LinkedHashMap<>();
        int[] semCategoria = {0, 0};
        int contados = 0;
        int pulados = 0;
        int naoAchados = 0;
        for (ItemContagem i : itens) {
            int[] acc = i.categoryId() == null ? semCategoria : porCat.computeIfAbsent(i.categoryId(), k -> new int[2]);
            acc[0]++;
            if (i.contado()) {
                acc[1]++;
                contados++;
                if (i.notFound()) {
                    naoAchados++;
                }
            } else if (i.skipped()) {
                pulados++;
            }
        }
        List<PorCategoria> lista = new ArrayList<>();
        porCat.forEach((cat, acc) -> lista.add(new PorCategoria(cat, nomes.getOrDefault(cat, "—"), acc[0], acc[1])));
        lista.sort(Comparator.comparing(PorCategoria::name));
        if (semCategoria[0] > 0) {
            lista.add(new PorCategoria(null, "Sem categoria", semCategoria[0], semCategoria[1]));
        }
        return new Progresso(itens.size(), contados, pulados, naoAchados, lista);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ItemCego> proximo(Long id, String after, String username) {
        ContagemCega c = exigir(id);
        FilaContagem fila = fila(c, username);
        return fila.proximo(after).map(i -> cego(i, fila));
    }

    @Override
    @Transactional(readOnly = true)
    public ItemCego item(Long id, String sku, String username) {
        ContagemCega c = exigir(id);
        FilaContagem fila = fila(c, username);
        return fila.ordem().stream().filter(i -> i.sku().equals(sku)).findFirst()
                .map(i -> cego(i, fila))
                .orElseThrow(() -> new CountItemNotInScopeException(id, sku));
    }

    /** Código do item ou do produto; no cigarro, o código de qualquer nível leva ao item do modelo. */
    @Override
    @Transactional(readOnly = true)
    public ItemCego porCodigo(Long id, String codigo, String username) {
        exigir(id);
        Optional<String> sku = repo.skuPorCodigo(id, codigo);
        if (sku.isEmpty()) {
            String doCatalogo = repo.skuDoCatalogo(codigo).orElse(codigo);
            sku = repo.itens(id).stream().filter(i -> i.cobre(doCatalogo)).map(ItemContagem::sku).findFirst();
        }
        return item(id, sku.orElseThrow(() -> new CountItemNotInScopeException(id, codigo)), username);
    }

    // ── Contagem ──────────────────────────────────────────────────────────────────────────────

    @Override
    @Transactional
    public ResultadoContagem contar(Long id, String sku, ValoresContados valores, String username) {
        ContagemCega c = exigir(id);
        c.exigirAberta();
        ItemContagem item = repo.item(id, sku).orElseThrow(() -> new CountItemNotInScopeException(id, sku));
        EsperadoNoMomento esperado = esperadoAgora(item, c.warehouseId());
        ItemContagem.Registro r = item.registrar(valores, esperado, config.get().recontagemAutomatica(), username,
                clock.instant());
        repo.salvarItem(id, r.item());

        // Era o último item que o gerente mandou recontar: a contagem volta sozinha para a revisão.
        if (r.resultado() == ResultadoContagem.ACCEPTED && item.aguardandoRecontagem() && c.submittedAt() != null
                && repo.itens(id).stream().noneMatch(ItemContagem::aguardandoRecontagem)) {
            repo.salvar(c.voltarParaRevisao(), clock.instant());
        }

        Map<String, Object> det = new HashMap<>();
        det.put("stockCountId", id);
        det.put("sku", sku);
        det.put("recountRequested", r.resultado() == ResultadoContagem.RECOUNT_REQUESTED);
        det.put("recount", item.recounted());
        det.put("notFound", valores.notFound());
        if (r.item().countedQuantity() != null) {
            det.put("counted", r.item().countedQuantity());
        }
        if (r.item().firstAttempt() != null) {
            det.put("firstAttempt", r.item().firstAttempt());
        }
        if (r.item().countedClosedBoxes() != null) {
            det.put("closedBoxes", r.item().countedClosedBoxes());
        }
        if (!valores.packaging().isEmpty()) {
            det.put("packaging", valores.porNivel());
        }
        audit.publish(AuditEvent.of(EventType.STOCK_COUNT_ITEM_COUNTED, username, det));
        return r.resultado();
    }

    /** §2.4: o saldo de agora; nas caixas, as fechadas de agora pela ordem de recebimento; no cigarro, cada nível. */
    private EsperadoNoMomento esperadoAgora(ItemContagem item, Long warehouseId) {
        return switch (item.kind()) {
            case CAIXAS -> EsperadoNoMomento.comCaixas(saldo(item.sku(), warehouseId),
                    boxes.find(item.sku(), warehouseId, Set.of(StockBoxStatus.FECHADA)).stream()
                            .sorted(Comparator.comparing(StockBox::receivedAt)
                                    .thenComparing(StockBox::id, Comparator.nullsLast(Comparator.naturalOrder())))
                            .map(StockBox::initialUnits).toList());
            case CIGARRO -> {
                Map<NivelCigarro, BigDecimal> porNivel = new EnumMap<>(NivelCigarro.class);
                item.cigarro().skus().forEach((n, s) -> porNivel.put(n, saldo(s, warehouseId)));
                yield EsperadoNoMomento.cigarro(item.cigarro(), porNivel);
            }
            default -> EsperadoNoMomento.unidades(saldo(item.sku(), warehouseId));
        };
    }

    private BigDecimal saldo(String sku, Long warehouseId) {
        return balances.findBySkuAndWarehouseId(sku, warehouseId).map(StockBalance::quantity).orElse(BigDecimal.ZERO);
    }

    @Override
    @Transactional
    public void pular(Long id, String sku, String username) {
        ContagemCega c = exigir(id);
        c.exigirAberta();
        ItemContagem item = repo.item(id, sku).orElseThrow(() -> new CountItemNotInScopeException(id, sku));
        if (!item.contado()) {
            repo.salvarItem(id, item.pular());
        }
    }

    @Override
    @Transactional
    public ContagemCega pausar(Long id, String username) {
        ContagemCega c = exigir(id).pausar(clock.instant());
        repo.salvar(c, clock.instant());
        audit.publish(AuditEvent.of(EventType.STOCK_COUNT_PAUSED, username, Map.of("stockCountId", id)));
        return c;
    }

    @Override
    @Transactional
    public ContagemCega retomar(Long id, String username) {
        ContagemCega c = exigir(id).retomar();
        repo.salvar(c, clock.instant());
        audit.publish(AuditEvent.of(EventType.STOCK_COUNT_RESUMED, username, Map.of("stockCountId", id)));
        return c;
    }

    @Override
    @Transactional
    public ResumoEnvio enviar(Long id, String username) {
        Instant agora = clock.instant();
        ContagemCega c = exigir(id).enviar(agora);
        List<ItemContagem> itens = repo.itens(id);
        int contados = (int) itens.stream().filter(ItemContagem::contado).count();
        int naoAchados = (int) itens.stream().filter(i -> i.contado() && i.notFound()).count();
        ResumoEnvio r = new ResumoEnvio(contados, itens.size() - contados, naoAchados);
        repo.salvar(c, agora);
        audit.publish(AuditEvent.of(EventType.STOCK_COUNT_SUBMITTED, username, Map.of("stockCountId", id,
                "counted", r.counted(), "skipped", r.skipped(), "notFound", r.notFound())));
        return r;
    }

    @Override
    @Transactional
    public ContagemCega cancelar(Long id, String username, boolean gerente) {
        ContagemCega atual = exigir(id);
        if (!atual.podeCancelar(username, gerente)) {
            throw new StockCountCancelForbiddenException(id);
        }
        Instant agora = clock.instant();
        ContagemCega c = atual.cancelar(agora);
        repo.salvar(c, agora);
        audit.publish(AuditEvent.of(EventType.STOCK_COUNT_CANCELLED, username, Map.of("stockCountId", id)));
        return c;
    }

    // ── Revisão (fatia C) ─────────────────────────────────────────────────────────────────────

    @Override
    @Transactional(readOnly = true)
    public Revisao revisao(Long id) {
        ContagemCega c = exigir(id);
        List<ItemContagem> itens = repo.itens(id);
        Map<String, PrecoDaFoto> foto = repo.foto(id);
        Map<String, ProdutoDoItem> produtos = repo.produtos(itens.stream().map(ItemContagem::sku).toList());
        List<String> todos = itens.stream().flatMap(i -> i.skus().stream()).toList();
        List<SaidaDeVenda> vendas = c.snapshotAt() == null || todos.isEmpty() ? List.of()
                : repo.vendasDesde(c.warehouseId(), todos, c.snapshotAt());

        List<ItemRevisao> linhas = new ArrayList<>();
        List<Valor> valores = new ArrayList<>();
        for (ItemContagem i : itens) {
            Valor v = valor(i, foto);
            valores.add(v);
            linhas.add(linha(c, i, v.diferenca(), v.custo(), v.venda(), foto, produtos.get(i.sku()), vendas));
        }
        return new Revisao(c.id(), c.displayNumber(), c.status(), c.startedBy(), c.snapshotAt(), c.submittedAt(),
                c.approvedBy(), c.approvedAt(), totais(valores), linhas);
    }

    /** A diferença de um item e quanto ela vale pelo custo e pelo preço da foto. */
    private record Valor(DiferencaItem diferenca, BigDecimal custo, BigDecimal venda) {
    }

    private Valor valor(ItemContagem i, Map<String, PrecoDaFoto> foto) {
        DiferencaItem d = DiferencaItem.de(i, tamanhoCaixaExtra(i, null));
        return new Valor(d, d.emReais(i, sku -> preco(foto.get(sku), true)),
                d.emReais(i, sku -> preco(foto.get(sku), false)));
    }

    private static Totais totais(List<Valor> valores) {
        int comDiferenca = 0;
        int caixasFaltando = 0;
        BigDecimal custo = BigDecimal.ZERO;
        BigDecimal venda = BigDecimal.ZERO;
        for (Valor v : valores) {
            if (v.diferenca().temDiferenca()) {
                comDiferenca++;
            }
            caixasFaltando += v.diferenca().caixasFaltando();
            custo = custo.add(v.custo());
            venda = venda.add(v.venda());
        }
        return new Totais(valores.size(), comDiferenca, custo, venda, caixasFaltando);
    }

    // ── Dashboard e última por categoria (fatia D) ────────────────────────────────────────────

    @Override
    @Transactional(readOnly = true)
    public List<AguardandoAprovacao> aguardandoAprovacao() {
        return repo.emRevisao().stream().map(c -> {
            Map<String, PrecoDaFoto> foto = repo.foto(c.id());
            return new AguardandoAprovacao(c.id(), c.displayNumber(),
                    totais(repo.itens(c.id()).stream().map(i -> valor(i, foto)).toList()));
        }).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<UltimaContagem> ultimaPorCategoria(String warehouseCode) {
        Long warehouseId = warehouseCode == null || warehouseCode.isBlank() ? null
                : warehouses.findByCode(warehouseCode).orElseThrow(() -> new WarehouseNotFoundException(warehouseCode))
                        .id();
        Map<Long, Instant> ultimas = new HashMap<>();
        repo.ultimaPorCategoria(warehouseId).forEach(u -> ultimas.put(u.categoryId(), u.at()));
        LocalDate hoje = LocalDate.ofInstant(clock.instant(), DiaComercial.ZONA_LOJA);
        return repo.categoriasContaveis().stream()
                .map(cat -> {
                    Instant at = ultimas.get(cat.id());
                    Long dias = at == null ? null
                            : ChronoUnit.DAYS.between(LocalDate.ofInstant(at, DiaComercial.ZONA_LOJA), hoje);
                    return new UltimaContagem(cat.id(), cat.id() == null ? "Sem categoria" : cat.name(), at, dias);
                })
                .sorted(Comparator.comparing(UltimaContagem::lastApprovedAt,
                                Comparator.nullsFirst(Comparator.naturalOrder()))
                        .thenComparing(UltimaContagem::name, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    private ItemRevisao linha(ContagemCega c, ItemContagem i, DiferencaItem d, BigDecimal dCusto, BigDecimal dVenda,
            Map<String, PrecoDaFoto> foto, ProdutoDoItem p, List<SaidaDeVenda> vendas) {
        Quantidades esperado;
        Quantidades contado = null;
        BigDecimal vendasDurante = BigDecimal.ZERO;
        if (i.contado()) {
            esperado = new Quantidades(zero(i.expectedAtCount()), i.expectedClosedAtCount(), i.expectedLooseAtCount(),
                    i.cigarro() == null ? null : i.cigarro().esperado());
            contado = new Quantidades(zero(i.expectedAtCount()).add(d.diffUnits()), i.countedClosedBoxes(),
                    i.countedLoose(), i.cigarro() == null ? null : i.cigarro().contado());
            vendasDurante = vendasDurante(i, c.snapshotAt(), i.countedAt(), vendas);
        } else {
            // Não contado: o esperado de referência é o da foto.
            BigDecimal naFoto = BigDecimal.ZERO;
            for (String s : i.skus()) {
                PrecoDaFoto f = foto.get(s);
                BigDecimal q = f == null ? BigDecimal.ZERO : zero(f.quantity());
                naFoto = naFoto.add(q.multiply(BigDecimal.valueOf(fator(i, s))));
            }
            esperado = new Quantidades(naFoto, null, null, null);
        }
        DecisaoDoItem dec = i.decisao();
        return new ItemRevisao(i.sku(), p == null ? i.sku() : p.productName(), p == null ? null : p.variantLabel(),
                p == null ? null : p.category(), i.kind(), esperado, contado, d.diffUnits(), dCusto, dVenda,
                vendasDurante, i.countedBy(), i.countedAt(), i.recounted(), i.firstAttempt(), i.skipped() && !i.contado(),
                i.notFound(), d.flags(), dec == null ? null : dec.decision(), dec == null ? null : dec.reason(),
                dec == null ? null : dec.reasonText(), dec == null ? null : dec.decidedBy(),
                dec == null ? null : dec.recountFor());
    }

    private static BigDecimal preco(PrecoDaFoto f, boolean custo) {
        if (f == null) {
            return BigDecimal.ZERO;
        }
        return zero(custo ? f.unitCost() : f.salePrice());
    }

    private static BigDecimal vendasDurante(ItemContagem i, Instant desde, Instant ate, List<SaidaDeVenda> vendas) {
        BigDecimal total = BigDecimal.ZERO;
        for (SaidaDeVenda v : vendas) {
            if (i.cobre(v.sku()) && desde != null && v.at().isAfter(desde) && !v.at().isAfter(ate)) {
                total = total.add(v.quantity().multiply(BigDecimal.valueOf(fator(i, v.sku()))));
            }
        }
        return total;
    }

    /** Quantas unidades do nível mais baixo o SKU vale dentro do item (1 fora do cigarro). */
    private static int fator(ItemContagem i, String sku) {
        if (i.cigarro() == null) {
            return 1;
        }
        for (var e : i.cigarro().skus().entrySet()) {
            if (e.getValue().equals(sku)) {
                return i.cigarro().fatores().get(e.getKey());
            }
        }
        return 1;
    }

    /** Tamanho das caixas a mais quando a contagem não teve fechada para medir: o informado ou a última entrada. */
    private Integer tamanhoCaixaExtra(ItemContagem i, Integer informado) {
        if (informado != null) {
            return informado;
        }
        if (i.kind() != TipoItemContagem.CAIXAS || !i.contado() || i.countedClosedBoxes() == null
                || i.expectedClosedAtCount() == null || i.countedClosedBoxes() <= i.expectedClosedAtCount()) {
            return null;
        }
        return boxes.lastComposition(i.sku()).map(ContagemCegaService::mediana).orElse(null);
    }

    private static Integer mediana(BoxComposition c) {
        if (c.boxes() == null || c.boxes().isEmpty()) {
            return null;
        }
        List<Integer> o = c.boxes().stream().sorted().toList();
        return o.get(o.size() / 2);
    }

    @Override
    @Transactional(readOnly = true)
    public List<MovimentoDoItem> movimentos(Long id, String sku) {
        ContagemCega c = exigir(id);
        ItemContagem item = repo.item(id, sku).orElseThrow(() -> new CountItemNotInScopeException(id, sku));
        Instant base = c.snapshotAt() != null ? c.snapshotAt() : c.createdAt();
        return repo.movimentos(c.warehouseId(), item.skus(), base.minus(ANTES_DA_FOTO)).stream()
                .map(m -> new MovimentoDoItem(m.id(), m.sku(), m.type(), m.quantity(), m.reason(), m.username(),
                        m.createdAt(), m.orderNumber(), m.boxCode()))
                .toList();
    }

    // ── Aprovação (fatia C) ───────────────────────────────────────────────────────────────────

    @Override
    @Transactional
    public Revisao aprovar(Long id, List<PedidoDecisao> decisoes, boolean finish, String username) {
        repo.travar(id);
        ContagemCega c = exigir(id);
        c.exigirEmRevisao();
        Long warehouseId = c.warehouseId();
        Warehouse wh = warehouses.findById(warehouseId)
                .orElseThrow(() -> new WarehouseNotFoundException(String.valueOf(warehouseId)));
        Instant agora = clock.instant();
        Map<String, ItemContagem> itens = new LinkedHashMap<>();
        repo.itens(id).forEach(i -> itens.put(i.sku(), i));

        boolean reabrir = false;
        for (PedidoDecisao p : decisoes == null ? List.<PedidoDecisao>of() : decisoes) {
            ItemContagem item = itens.get(p.sku());
            if (item == null) {
                throw new CountItemNotInScopeException(id, p.sku());
            }
            if (item.decisao() != null && item.decisao().aprovado()) {
                throw new CountItemAlreadyApprovedException(id, p.sku());
            }
            DecisaoDoItem d = DecisaoDoItem.pedida(p.decision(), p.reason(), p.reasonText(), p.recountBy(),
                    username, agora);
            ItemContagem novo;
            DiferencaItem dif = DiferencaItem.de(item, tamanhoCaixaExtra(item, p.extraBoxUnits()));
            switch (d.decision()) {
                case APROVADO -> {
                    if (!item.contado()) {
                        throw new InvalidCountDecisionException("o item " + p.sku()
                                + " não foi contado: peça recontagem ou ignore");
                    }
                    aplicar(c, wh, item, dif, d, username, agora);
                    novo = item.decidir(d);
                    repo.gravarDiferenca(id, item.sku(), item.expectedAtCount(), dif.diffUnits());
                }
                case IGNORADO -> {
                    novo = item.decidir(d);
                    if (item.contado()) {
                        repo.gravarDiferenca(id, item.sku(), item.expectedAtCount(), dif.diffUnits());
                    }
                }
                default -> {
                    novo = item.pedirRecontagem(d);
                    repo.gravarDiferenca(id, item.sku(), null, null);
                    reabrir = true;
                }
            }
            repo.salvarItem(id, novo);
            itens.put(item.sku(), novo);
            auditarDecisao(id, novo, d, dif, username);
        }
        if (reabrir && c.status() == com.cernecommerce.core.domain.model.estoque.StockCountStatus.EM_REVISAO) {
            c = c.reabrirParaRecontagem();
            repo.salvar(c, agora);
        }
        if (finish) {
            encerrar(c, itens, username, agora);
        }
        return revisao(id);
    }

    /**
     * {@code finish}: sem diferença, aprovado sem movimento; com diferença e sem decisão, IGNORADO. Fica PARCIAL com
     * algum ignorado ou recontagem pendente, senão APROVADA.
     */
    private void encerrar(ContagemCega c, Map<String, ItemContagem> itens, String username, Instant agora) {
        boolean parcial = false;
        int aprovados = 0;
        int ignorados = 0;
        int recontagem = 0;
        for (ItemContagem i : itens.values()) {
            if (i.aguardandoRecontagem()) {
                parcial = true;
                recontagem++;
                continue;
            }
            if (!i.contado()) {
                continue;
            }
            if (i.decisao() == null) {
                DiferencaItem d = DiferencaItem.de(i, null);
                DecisaoDoItem dec = d.temDiferenca() ? DecisaoDoItem.ignoradoAoEncerrar(username, agora)
                        : DecisaoDoItem.implicita(username, agora);
                repo.salvarItem(c.id(), i.decidir(dec));
                repo.gravarDiferenca(c.id(), i.sku(), i.expectedAtCount(), d.diffUnits());
                if (d.temDiferenca()) {
                    parcial = true;
                    ignorados++;
                } else {
                    aprovados++;
                }
            } else if (i.decisao().decision() == DecisaoContagem.IGNORADO) {
                parcial = true;
                ignorados++;
            } else {
                aprovados++;
            }
        }
        ContagemCega fim = c.encerrar(parcial, username, agora);
        repo.salvar(fim, agora);
        audit.publish(AuditEvent.of(EventType.STOCK_COUNT_APPROVED, username, Map.of("stockCountId", c.id(),
                "status", fim.status().name(), "approved", aprovados, "ignored", ignorados, "recount", recontagem)));
    }

    /**
     * Lança o ajuste de um item aprovado, com origem {@code STOCK_COUNT}. Caixas: as fechadas a menos (as mais
     * recentes ainda fechadas) viram PERDIDA antes da saída, para a saída sair das soltas; as a mais nascem depois da
     * entrada. Cigarro: um movimento por nível.
     */
    private void aplicar(ContagemCega c, Warehouse wh, ItemContagem item, DiferencaItem d, DecisaoDoItem dec,
            String username, Instant agora) {
        String motivo = "Contagem #" + (c.displayNumber() == null ? c.id() : c.displayNumber()) + " · "
                + dec.reason().name() + (dec.reasonText() == null ? "" : ": " + dec.reasonText());
        try (var escopo = StockMovementOriginContext.open(
                new StockMovementOrigin(StockMovementOriginType.STOCK_COUNT, c.id()))) {
            switch (item.kind()) {
                case CAIXAS -> {
                    if (d.caixasFaltando() > 0) {
                        List<StockBox> maisRecentes = boxes.find(item.sku(), wh.id(), Set.of(StockBoxStatus.FECHADA))
                                .stream()
                                .sorted(Comparator.comparing(StockBox::receivedAt).reversed()
                                        .thenComparing(StockBox::id, Comparator.nullsLast(Comparator.reverseOrder())))
                                .limit(d.caixasFaltando()).toList();
                        for (StockBox b : maisRecentes) {
                            StockBox perdida = boxes.save(b.perder(c.id(), agora));
                            audit.publish(AuditEvent.of(EventType.STOCK_BOX_LOST, username, caixa(c, wh, perdida)));
                        }
                    }
                    movimentar(item.sku(), wh, d.diffUnits(), motivo, username);
                    if (d.caixasSobrando() > 0 && d.unidadesPorCaixaExtra() > 0) {
                        for (int k = 0; k < d.caixasSobrando(); k++) {
                            StockBox nova = boxes.save(StockBox.daContagem(item.sku(), wh.id(),
                                    d.unidadesPorCaixaExtra(), c.id(), agora));
                            audit.publish(AuditEvent.of(EventType.STOCK_BOX_CREATED, username, caixa(c, wh, nova)));
                        }
                    }
                }
                case CIGARRO -> d.porNivel().forEach((nivel, delta) ->
                        movimentar(item.cigarro().skus().get(nivel), wh, delta, motivo, username));
                default -> movimentar(item.sku(), wh, d.diffUnits(), motivo, username);
            }
        }
    }

    /**
     * O delta vira ENTRADA ou SAIDA. A saída nunca passa do saldo de agora (venda depois da contagem pode já ter
     * levado parte): o que faltar não vira erro nem quebra de embalagem.
     */
    private void movimentar(String sku, Warehouse wh, BigDecimal delta, String motivo, String username) {
        if (delta.signum() > 0) {
            estoque.adjustStock(sku, wh.code(), MovementType.ENTRADA, delta, motivo, username);
        } else if (delta.signum() < 0) {
            BigDecimal q = delta.negate().min(saldo(sku, wh.id()));
            if (q.signum() > 0) {
                estoque.adjustStock(sku, wh.code(), MovementType.SAIDA, q, motivo, username);
            }
        }
    }

    private static Map<String, Object> caixa(ContagemCega c, Warehouse wh, StockBox b) {
        Map<String, Object> det = new LinkedHashMap<>();
        det.put("stockCountId", c.id());
        det.put("sku", b.sku());
        if (b.id() != null) {
            det.put("boxId", b.id());
        }
        if (b.code() != null) {
            det.put("code", b.code());
        }
        det.put("units", b.initialUnits());
        det.put("warehouseCode", wh.code());
        return det;
    }

    private void auditarDecisao(Long id, ItemContagem item, DecisaoDoItem d, DiferencaItem dif, String username) {
        Map<String, Object> det = new LinkedHashMap<>();
        det.put("stockCountId", id);
        det.put("sku", item.sku());
        det.put("decision", d.decision().name());
        if (d.reason() != null) {
            det.put("reason", d.reason().name());
        }
        if (d.reasonText() != null) {
            det.put("reasonText", d.reasonText());
        }
        if (d.recountFor() != null) {
            det.put("recountBy", d.recountFor());
        }
        det.put("diffUnits", dif.diffUnits());
        audit.publish(AuditEvent.of(EventType.STOCK_COUNT_ITEM_DECIDED, username, det));
    }

    // ── Auxiliares ────────────────────────────────────────────────────────────────────────────

    private ContagemCega exigir(Long id) {
        return repo.buscar(id).orElseThrow(() -> new StockCountNotFoundException(id));
    }

    private FilaContagem fila(ContagemCega c, String username) {
        return FilaContagem.de(repo.itens(c.id()), c.categoriasDe(username), c.categoriasDosOutros(username),
                username);
    }

    private ItemCego cego(ItemContagem i, FilaContagem fila) {
        ProdutoDoItem p = repo.produtos(List.of(i.sku())).get(i.sku());
        Contado contado = i.contado()
                ? new Contado(i.kind() == TipoItemContagem.UNIDADES ? i.countedQuantity() : null,
                        i.countedClosedBoxes(), i.countedLoose(), i.scannedBoxCodes(),
                        i.cigarro() == null ? null : i.cigarro().contado(), i.notFound())
                : null;
        return new ItemCego(i.sku(), p == null ? i.sku() : p.productName(), p == null ? null : p.variantLabel(),
                p == null ? null : p.brand(), p == null ? null : p.category(), p == null ? null : p.barcode(),
                p == null ? null : p.imageUrl(), i.kind(), i.cigarro() == null ? null : i.cigarro().skus(),
                fila.posicao(i.sku()), fila.total(), contado, i.skipped() && !i.contado());
    }

    private static BigDecimal zero(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }
}
