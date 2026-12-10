package com.cernecommerce.core.service;

import com.cernecommerce.core.domain.event.AuditEvent;
import com.cernecommerce.core.domain.exception.estoque.InvalidProdutoTesteException;
import com.cernecommerce.core.domain.exception.estoque.ProductNotFoundException;
import com.cernecommerce.core.domain.exception.estoque.ProdutoTesteJaDecididoException;
import com.cernecommerce.core.domain.exception.estoque.ProdutoTesteNotFoundException;
import com.cernecommerce.core.domain.model.estoque.Warehouse;
import com.cernecommerce.core.domain.model.estoque.teste.AcaoReprovado;
import com.cernecommerce.core.domain.model.estoque.teste.CalculadoraTeste;
import com.cernecommerce.core.domain.model.estoque.teste.EstoqueConfig;
import com.cernecommerce.core.domain.model.estoque.teste.MovimentoTeste;
import com.cernecommerce.core.domain.model.estoque.teste.ProdutoTeste;
import com.cernecommerce.core.domain.model.estoque.teste.RegrasTeste;
import com.cernecommerce.core.domain.model.estoque.teste.TesteMetricas;
import com.cernecommerce.core.domain.model.estoque.teste.TesteOrdem;
import com.cernecommerce.core.domain.model.estoque.teste.TesteStatus;
import com.cernecommerce.core.domain.model.estoque.teste.TesteVeredito;
import com.cernecommerce.core.domain.model.estoque.teste.TesteVisoes;
import com.cernecommerce.core.domain.model.notification.NotificationType;
import com.cernecommerce.core.ports.in.EstoqueUseCase;
import com.cernecommerce.core.ports.in.NotificationUseCase;
import com.cernecommerce.core.ports.in.ProdutoTesteUseCase;
import com.cernecommerce.core.ports.out.AfterCommitExecutor;
import com.cernecommerce.core.ports.out.SystemConfigPort;
import com.cernecommerce.core.ports.out.estoque.EstoqueConfigRepository;
import com.cernecommerce.core.ports.out.estoque.ProductRepository;
import com.cernecommerce.core.ports.out.estoque.ProdutoTesteDadosQuery;
import com.cernecommerce.core.ports.out.estoque.ProdutoTesteDadosQuery.ProdutoInfo;
import com.cernecommerce.core.ports.out.estoque.ProdutoTesteRepository;
import com.cernecommerce.core.ports.out.event.AuditEventPublisherPort;
import com.cernecommerce.core.ports.out.user.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Produtos em teste (PROMPT_BACKEND_PRODUTOS_EM_TESTE). Métricas calculadas na leitura (são poucos produtos);
 * o teste congelado ({@code PARA_DECIDIR}, {@code ENCERRADO}) lê o snapshot gravado na transição.
 *
 * <p>Transições: o job diário passa os vencidos para {@code PARA_DECIDIR}; o lote que esgota vai na hora, pelo
 * gancho que roda depois de cada movimentação ({@link #aposMovimentacao}); e toda leitura de um teste em andamento
 * também confere, para o teste não ficar esperando o job.</p>
 */
public class ProdutoTesteService implements ProdutoTesteUseCase {

    private static final Logger log = LoggerFactory.getLogger(ProdutoTesteService.class);

    static final ZoneId ZONA = ZoneId.of("America/Sao_Paulo");
    static final String PERMISSAO = "ESTOQUE_PRODUCT_MANAGE";
    /** A "margem mínima da loja" do preço de liquidação: o mesmo limite do filtro "Margem baixa" (V221). */
    static final String MARGEM_MINIMA_KEY = "precificacao.margem.baixa-percent";
    static final BigDecimal MARGEM_MINIMA_PADRAO = BigDecimal.valueOf(20);
    static final int LIMITE_ENCERRADOS = 100;
    /** Quantos encerrados entram na mediana da categoria. */
    static final int AMOSTRA_CATEGORIA = 500;
    static final String NOTA_RECOMPRA = "Recompra após teste";
    private static final String AVISO_BATCH = ProdutoTesteService.class.getName() + ".aviso";
    private static final String AUDITORIA_BATCH = ProdutoTesteService.class.getName() + ".auditoria";

    private final ProdutoTesteRepository repository;
    private final EstoqueConfigRepository configRepository;
    private final ProdutoTesteDadosQuery dados;
    private final ProductRepository productRepository;
    private final Supplier<EstoqueUseCase> estoque;
    private final NotificationUseCase notificationUseCase;
    private final UserRepository userRepository;
    private final AuditEventPublisherPort auditPublisher;
    private final AfterCommitExecutor afterCommit;
    private final SystemConfigPort systemConfig;
    private final Clock clock;

    /**
     * @param estoque resolvido na hora do uso: o {@code EstoqueService} também depende deste serviço (gancho da
     *                movimentação)
     */
    public ProdutoTesteService(ProdutoTesteRepository repository, EstoqueConfigRepository configRepository,
            ProdutoTesteDadosQuery dados, ProductRepository productRepository, Supplier<EstoqueUseCase> estoque,
            NotificationUseCase notificationUseCase, UserRepository userRepository,
            AuditEventPublisherPort auditPublisher, AfterCommitExecutor afterCommit, SystemConfigPort systemConfig,
            Clock clock) {
        this.repository = repository;
        this.configRepository = configRepository;
        this.dados = dados;
        this.productRepository = productRepository;
        this.estoque = estoque;
        this.notificationUseCase = notificationUseCase;
        this.userRepository = userRepository;
        this.auditPublisher = auditPublisher;
        this.afterCommit = afterCommit;
        this.systemConfig = systemConfig;
        this.clock = clock;
    }

    // ── Marcação ────────────────────────────────────────────────────────────────────────────────

    @Override
    @Transactional
    public boolean marcar(String sku, boolean testProduct, String username) {
        boolean anterior = productRepository.findTestProduct(sku)
                .orElseThrow(() -> new ProductNotFoundException(sku));
        if (anterior != testProduct) {
            productRepository.updateTestProduct(sku, testProduct);
        }
        ProdutoInfo produto = dados.produto(sku).orElseThrow(() -> new ProductNotFoundException(sku));
        Optional<ProdutoTeste> aberto = repository.findAbertoByProductId(produto.id());
        if (testProduct && aberto.isEmpty()) {
            abrir(produto);
        } else if (!testProduct && aberto.isPresent()) {
            // Desmarcar sem decisão descarta o teste: não vai para o histórico.
            repository.delete(aberto.get().id());
        }
        return anterior;
    }

    private ProdutoTeste abrir(ProdutoInfo produto) {
        Instant agora = clock.instant();
        // Produto testado antes: o teste novo começa na primeira entrada depois da última decisão.
        Instant desde = repository.findHistorico(produto.id()).stream()
                .map(ProdutoTeste::decididoEm).filter(Objects::nonNull).findFirst().orElse(null);
        Instant inicio = dados.primeiraEntrada(produto, desde)
                .orElseGet(() -> desde == null && produto.criadoEm() != null ? produto.criadoEm() : agora);
        if (inicio.isAfter(agora)) {
            inicio = agora;
        }
        EstoqueConfig config = configRepository.get();
        return repository.save(ProdutoTeste.abrir(produto.id(), produto.sku(), inicio, config.testePrazoDias(), ZONA,
                agora));
    }

    // ── Leitura ─────────────────────────────────────────────────────────────────────────────────

    /** Um teste com os números calculados (ou o snapshot) e o saldo da loja. */
    private record Calculo(ProdutoTeste teste, ProdutoInfo produto, TesteMetricas metricas, TesteVeredito sugerido,
            BigDecimal estoqueAtual, Map<String, BigDecimal> saldo) {
    }

    @Override
    @Transactional
    public TesteVisoes.Lista listar(TesteStatus status, TesteOrdem ordem) {
        Instant agora = clock.instant();
        EstoqueConfig config = configRepository.get();
        List<ProdutoTeste> abertos = repository.findAbertos();
        List<ProdutoTeste> encerrados = repository.findEncerrados(AMOSTRA_CATEGORIA);
        Map<Long, ProdutoInfo> produtos = produtosDe(abertos, encerrados);

        List<Calculo> calculos = new ArrayList<>();
        for (ProdutoTeste t : abertos) {
            ProdutoInfo p = produtos.get(t.productId());
            if (p != null) {
                calculos.add(avaliarECalcular(t, p, config, agora));
            }
        }
        for (ProdutoTeste t : encerrados) {
            ProdutoInfo p = produtos.get(t.productId());
            if (p != null && t.metricasSnapshot() != null) {
                calculos.add(new Calculo(t, p, t.metricasSnapshot(), t.vereditoSugerido(), null, null));
            }
        }
        Map<String, TesteMetricas.ComparacaoCategoria> comparacoes = comparacoes(calculos);

        Map<TesteStatus, Long> contadores = new EnumMap<>(TesteStatus.class);
        for (TesteStatus s : TesteStatus.values()) {
            contadores.put(s, 0L);
        }
        calculos.stream().filter(c -> c.teste().aberto())
                .forEach(c -> contadores.merge(c.teste().status(), 1L, Long::sum));
        contadores.put(TesteStatus.ENCERRADO, repository.countEncerrados());

        TesteStatus filtro = status == null ? TesteStatus.EM_TESTE : status;
        List<Calculo> doStatus = calculos.stream().filter(c -> c.teste().status() == filtro)
                .limit(filtro == TesteStatus.ENCERRADO ? LIMITE_ENCERRADOS : Long.MAX_VALUE)
                .toList();
        // O saldo só foi lido para os abertos; o encerrado mostra o saldo de hoje também.
        List<TesteVisoes.Resumo> itens = new ArrayList<>();
        for (Calculo c : ordenar(doStatus, ordem)) {
            BigDecimal estoqueAtual = c.estoqueAtual() != null ? c.estoqueAtual() : soma(dados.saldo(c.produto()));
            itens.add(resumo(c, estoqueAtual, comparacoes.get(c.produto().categoria()), agora));
        }
        return new TesteVisoes.Lista(itens, contadores);
    }

    @Override
    @Transactional
    public TesteVisoes.DoProduto doProduto(String sku) {
        ProdutoInfo produto = dados.produto(sku).orElseThrow(() -> new ProductNotFoundException(sku));
        Instant agora = clock.instant();
        EstoqueConfig config = configRepository.get();
        TesteVisoes.Detalhe atual = repository.findAbertoByProductId(produto.id())
                .map(t -> detalhe(avaliar(t, produto, config, agora), produto, config, agora))
                .orElse(null);
        return new TesteVisoes.DoProduto(atual, repository.findHistorico(produto.id()));
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, TesteVisoes.Catalogo> resumoCatalogo(Collection<String> skusPai) {
        Map<String, TesteVisoes.Catalogo> out = new HashMap<>();
        if (skusPai == null || skusPai.isEmpty()) {
            return out;
        }
        Set<String> pedidos = Set.copyOf(skusPai);
        List<ProdutoTeste> abertos = repository.findAbertos().stream().filter(t -> pedidos.contains(t.sku())).toList();
        if (abertos.isEmpty()) {
            return out;
        }
        Instant agora = clock.instant();
        LocalDate hoje = agora.atZone(ZONA).toLocalDate();
        EstoqueConfig config = configRepository.get();
        Map<Long, ProdutoInfo> produtos = dados.produtos(abertos.stream().map(ProdutoTeste::productId).toList());
        for (ProdutoTeste t : abertos) {
            ProdutoInfo p = produtos.get(t.productId());
            if (p != null) {
                Calculo c = calcular(t, p, config, agora);
                out.put(t.sku(), new TesteVisoes.Catalogo(t.diaAtual(hoje, ZONA), t.prazoTotal(),
                        c.metricas().percentVendido()));
            }
        }
        return out;
    }

    @Override
    @Transactional(readOnly = true)
    public List<TesteVisoes.Aviso> avisosParaDecidir() {
        List<ProdutoTeste> paraDecidir = repository.findAbertos().stream()
                .filter(t -> t.status() == TesteStatus.PARA_DECIDIR).toList();
        if (paraDecidir.isEmpty()) {
            return List.of();
        }
        Map<Long, ProdutoInfo> produtos = dados.produtos(paraDecidir.stream().map(ProdutoTeste::productId).toList());
        List<TesteVisoes.Aviso> out = new ArrayList<>();
        for (ProdutoTeste t : paraDecidir) {
            ProdutoInfo p = produtos.get(t.productId());
            if (p != null && t.metricasSnapshot() != null) {
                out.add(aviso(t, p, t.metricasSnapshot()));
            }
        }
        return out;
    }

    // ── Decisão e edição ────────────────────────────────────────────────────────────────────────

    @Override
    @Transactional
    public TesteVisoes.DoProduto decidir(String sku, TesteVisoes.Decisao d, String username) {
        if (d == null || d.veredito() == null) {
            throw new InvalidProdutoTesteException("veredito", "obrigatório");
        }
        ProdutoInfo produto = dados.produto(sku).orElseThrow(() -> new ProductNotFoundException(sku));
        Instant agora = clock.instant();
        EstoqueConfig config = configRepository.get();
        // Sem passar por avaliar(): quem está decidindo não precisa do aviso de "terminou".
        ProdutoTeste teste = abertoOuErro(produto);
        Calculo c = calcular(teste, produto, config, agora);

        Map<String, Object> auditoria = new LinkedHashMap<>();
        auditoria.put("sku", produto.sku());
        auditoria.put("veredito", d.veredito().name());
        auditoria.put("vereditoSugerido", c.sugerido() == null ? null : c.sugerido().name());
        auditoria.put("percentVendido", c.metricas().percentVendido());
        if (d.observacao() != null && !d.observacao().isBlank()) {
            auditoria.put("observacao", d.observacao());
        }

        ProdutoTeste decidido = switch (d.veredito()) {
            case APROVADO -> aprovar(teste, produto, c, d, username, agora, auditoria);
            case OBSERVAR -> observar(teste, d, agora, auditoria);
            case REPROVADO -> reprovar(teste, produto, c, d, username, agora, auditoria);
        };
        repository.save(decidido);
        auditar(AuditEvent.EventType.PRODUTO_TESTE_DECIDIDO, username, auditoria);
        return doProduto(produto.sku());
    }

    private ProdutoTeste aprovar(ProdutoTeste teste, ProdutoInfo produto, Calculo c, TesteVisoes.Decisao d,
            String username, Instant agora, Map<String, Object> auditoria) {
        boolean simples = produto.variantes().isEmpty();
        if (simples && d.estoqueMinimo() == null) {
            throw new InvalidProdutoTesteException("estoqueMinimo", "obrigatório para aprovar");
        }
        if (d.estoqueMinimo() != null && d.estoqueMinimo().signum() < 0) {
            throw new InvalidProdutoTesteException("estoqueMinimo", "não pode ser negativo");
        }
        if (d.recompraQtd() != null && d.recompraQtd().signum() < 0) {
            throw new InvalidProdutoTesteException("recompraQtd", "não pode ser negativa");
        }
        productRepository.updateTestProduct(produto.sku(), false);
        // 1ª versão: mínimo e recompra só no produto simples. Com variações, o dono ajusta na ficha.
        if (simples) {
            Warehouse deposito = estoque.get().getDefaultWarehouse();
            estoque.get().setReorderPoint(produto.sku(), deposito.code(), d.estoqueMinimo());
            auditoria.put("estoqueMinimo", d.estoqueMinimo());
            auditoria.put("deposito", deposito.code());
            if (d.recompraQtd() != null && d.recompraQtd().signum() > 0) {
                estoque.get().upsertReplenishmentItem(produto.sku(), deposito.code(), d.recompraQtd(), NOTA_RECOMPRA,
                        username);
                auditoria.put("recompraQtd", d.recompraQtd());
            }
        }
        return teste.encerrar(TesteVeredito.APROVADO, null, username, agora, observacao(d), c.metricas(),
                c.sugerido());
    }

    private ProdutoTeste observar(ProdutoTeste teste, TesteVisoes.Decisao d, Instant agora,
            Map<String, Object> auditoria) {
        Integer dias = d.estenderDias();
        if (dias == null || (dias != 15 && dias != 30)) {
            throw new InvalidProdutoTesteException("estenderDias", "deve ser 15 ou 30");
        }
        auditoria.put("estenderDias", dias);
        return teste.observar(dias, agora, ZONA);
    }

    private ProdutoTeste reprovar(ProdutoTeste teste, ProdutoInfo produto, Calculo c, TesteVisoes.Decisao d,
            String username, Instant agora, Map<String, Object> auditoria) {
        if (d.acaoReprovado() == null) {
            throw new InvalidProdutoTesteException("acaoReprovado", "obrigatória para reprovar");
        }
        auditoria.put("acaoReprovado", d.acaoReprovado().name());
        productRepository.updateTestProduct(produto.sku(), false);
        ProdutoTeste reprovado = teste.encerrar(TesteVeredito.REPROVADO, d.acaoReprovado(), username, agora,
                observacao(d), c.metricas(), c.sugerido());
        if (d.acaoReprovado() == AcaoReprovado.DESATIVAR_AO_ZERAR && c.estoqueAtual().signum() <= 0) {
            desativar(produto, username);
            reprovado = reprovado.desativado();
        }
        return reprovado;
    }

    @Override
    @Transactional
    public TesteVisoes.Detalhe reprogramar(String sku, Instant inicioEm, Integer prazoDias, String username) {
        if (inicioEm == null && prazoDias == null) {
            throw new InvalidProdutoTesteException("inicioEm", "informe inicioEm e/ou prazoDias");
        }
        if (prazoDias != null && prazoDias < 1) {
            throw new InvalidProdutoTesteException("prazoDias", "deve ser pelo menos 1");
        }
        Instant agora = clock.instant();
        if (inicioEm != null && inicioEm.isAfter(agora)) {
            throw new InvalidProdutoTesteException("inicioEm", "não pode estar no futuro");
        }
        ProdutoInfo produto = dados.produto(sku).orElseThrow(() -> new ProductNotFoundException(sku));
        ProdutoTeste atual = abertoOuErro(produto);
        EstoqueConfig config = configRepository.get();
        ProdutoTeste novo = repository.save(atual.reprogramar(inicioEm, prazoDias, ZONA));
        novo = avaliar(novo, produto, config, agora);

        Map<String, Object> auditoria = new LinkedHashMap<>();
        auditoria.put("sku", produto.sku());
        auditoria.put("inicioAntes", atual.inicioEm().toString());
        auditoria.put("inicioDepois", novo.inicioEm().toString());
        auditoria.put("prazoAntes", atual.prazoDias());
        auditoria.put("prazoDepois", novo.prazoDias());
        auditar(AuditEvent.EventType.PRODUTO_TESTE_ALTERADO, username, auditoria);
        return detalhe(novo, produto, config, agora);
    }

    private ProdutoTeste abertoOuErro(ProdutoInfo produto) {
        return repository.findAbertoByProductId(produto.id()).orElseThrow(() ->
                repository.findHistorico(produto.id()).isEmpty()
                        ? new ProdutoTesteNotFoundException(produto.sku())
                        : new ProdutoTesteJaDecididoException(produto.sku()));
    }

    // ── Configuração ────────────────────────────────────────────────────────────────────────────

    @Override
    @Transactional(readOnly = true)
    public EstoqueConfig config() {
        return configRepository.get();
    }

    @Override
    @Transactional
    public EstoqueConfig salvarConfig(EstoqueConfig config, String username) {
        EstoqueConfig antes = configRepository.get();
        EstoqueConfig salva = configRepository.save(config.validar());
        Map<String, Object> auditoria = new LinkedHashMap<>();
        auditoria.put("antes", antes.toString());
        auditoria.put("depois", salva.toString());
        auditar(AuditEvent.EventType.ESTOQUE_CONFIG_UPDATED, username, auditoria);
        return salva;
    }

    // ── Transições automáticas ──────────────────────────────────────────────────────────────────

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void aposMovimentacao(Set<String> skusPai) {
        if (skusPai == null || skusPai.isEmpty()) {
            return;
        }
        Set<String> monitorados = repository.skusMonitorados();
        List<String> afetados = skusPai.stream().filter(monitorados::contains).toList();
        if (afetados.isEmpty()) {
            return;
        }
        Instant agora = clock.instant();
        EstoqueConfig config = configRepository.get();
        for (String sku : afetados) {
            try {
                dados.produto(sku).ifPresent(produto -> {
                    repository.findAbertoByProductId(produto.id())
                            .filter(t -> t.status() == TesteStatus.EM_TESTE)
                            .ifPresent(t -> avaliar(t, produto, config, agora));
                    for (ProdutoTeste pendente : repository.findDesativarPendentes(List.of(produto.id()))) {
                        if (soma(dados.saldo(produto)).signum() <= 0) {
                            desativar(produto, "sistema");
                            repository.save(pendente.desativado());
                        }
                    }
                });
            } catch (RuntimeException ex) {
                // O gancho roda depois do commit da venda: falhar aqui não pode desfazer nada, só registrar.
                log.error("produto_teste.apos_movimentacao.falhou sku={} erro={}", sku, ex.getMessage(), ex);
            }
        }
    }

    @Override
    @Transactional
    public int fecharVencidos() {
        Instant agora = clock.instant();
        LocalDate hoje = agora.atZone(ZONA).toLocalDate();
        EstoqueConfig config = configRepository.get();
        List<ProdutoTeste> vencidos = repository.findAbertos().stream()
                .filter(t -> t.status() == TesteStatus.EM_TESTE && t.prazoVencido(hoje)).toList();
        if (vencidos.isEmpty()) {
            return 0;
        }
        Map<Long, ProdutoInfo> produtos = dados.produtos(vencidos.stream().map(ProdutoTeste::productId).toList());
        int fechados = 0;
        for (ProdutoTeste t : vencidos) {
            ProdutoInfo p = produtos.get(t.productId());
            if (p != null && avaliar(t, p, config, agora).status() == TesteStatus.PARA_DECIDIR) {
                fechados++;
            }
        }
        return fechados;
    }

    /**
     * Teste em andamento cujo prazo venceu ou cujo lote esgotou vai para {@code PARA_DECIDIR}, com o snapshot e o
     * aviso. O vencido congela no instante do vencimento: venda depois dele não entra.
     */
    private ProdutoTeste avaliar(ProdutoTeste t, ProdutoInfo p, EstoqueConfig config, Instant agora) {
        if (t.status() != TesteStatus.EM_TESTE) {
            return t;
        }
        boolean vencido = t.prazoVencido(agora.atZone(ZONA).toLocalDate());
        Instant venceEm = t.venceEm(ZONA);
        Instant ate = vencido && venceEm.isBefore(agora) ? venceEm : agora;
        Map<String, BigDecimal> saldo = dados.saldo(p);
        TesteMetricas m = CalculadoraTeste.calcular(dados.movimentos(p, t.inicioEm()),
                parametros(t, p, saldo, ate)).metricas();
        if (!vencido && !m.esgotou()) {
            return t;
        }
        TesteVeredito sugerido = RegrasTeste.vereditoSugerido(m, config, venceEm);
        ProdutoTeste congelado = repository.save(t.paraDecidir(ate, m, sugerido));
        TesteVisoes.Aviso aviso = aviso(congelado, p, m);
        afterCommit.accumulate(AVISO_BATCH, aviso, this::enviarAvisos);
        log.info("produto_teste.para_decidir sku={} motivo={} percent={}", p.sku(),
                aviso.esgotou() ? "ESGOTOU" : "PRAZO", m.percentVendido());
        return congelado;
    }

    private Calculo avaliarECalcular(ProdutoTeste t, ProdutoInfo p, EstoqueConfig config, Instant agora) {
        return calcular(avaliar(t, p, config, agora), p, config, agora);
    }

    private Calculo calcular(ProdutoTeste t, ProdutoInfo p, EstoqueConfig config, Instant agora) {
        Map<String, BigDecimal> saldo = dados.saldo(p);
        if (t.status() != TesteStatus.EM_TESTE && t.metricasSnapshot() != null) {
            return new Calculo(t, p, t.metricasSnapshot(), t.vereditoSugerido(), soma(saldo), saldo);
        }
        TesteMetricas m = CalculadoraTeste.calcular(dados.movimentos(p, t.inicioEm()),
                parametros(t, p, saldo, agora)).metricas();
        return new Calculo(t, p, m, RegrasTeste.vereditoSugerido(m, config, t.venceEm(ZONA)), soma(saldo), saldo);
    }

    private TesteVisoes.Detalhe detalhe(ProdutoTeste t, ProdutoInfo p, EstoqueConfig config, Instant agora) {
        Map<String, BigDecimal> saldo = dados.saldo(p);
        List<MovimentoTeste> movimentos = dados.movimentos(p, t.inicioEm());
        Instant ate = t.status() == TesteStatus.EM_TESTE || t.congeladoEm() == null ? agora : t.congeladoEm();
        CalculadoraTeste.Resultado total = CalculadoraTeste.calcular(movimentos, parametros(t, p, saldo, ate));
        boolean congelado = t.status() != TesteStatus.EM_TESTE && t.metricasSnapshot() != null;
        TesteMetricas metricas = congelado ? t.metricasSnapshot() : total.metricas();
        TesteVeredito sugerido = congelado ? t.vereditoSugerido()
                : RegrasTeste.vereditoSugerido(metricas, config, t.venceEm(ZONA));

        List<TesteVisoes.Variante> variantes = new ArrayList<>();
        for (ProdutoTesteDadosQuery.Variante v : p.variantes()) {
            List<MovimentoTeste> daVariante = movimentos.stream().filter(m -> m.sku().equals(v.sku())).toList();
            Map<String, BigDecimal> saldoVariante = saldo.containsKey(v.sku())
                    ? Map.of(v.sku(), saldo.get(v.sku())) : Map.of();
            variantes.add(new TesteVisoes.Variante(v.sku(), v.nome(), CalculadoraTeste.calcular(daVariante,
                    new CalculadoraTeste.Parametros(t.inicioEm(), t.loteFechadoEm(), ate, ZONA, p.custo(),
                            saldoVariante)).metricas()));
        }

        BigDecimal estoqueAtual = soma(saldo);
        Calculo calculo = new Calculo(t, p, metricas, sugerido, estoqueAtual, saldo);
        TesteMetricas.ComparacaoCategoria comparacao = comparacaoDaCategoria(p, config, agora, calculo);
        return new TesteVisoes.Detalhe(resumo(calculo, estoqueAtual, comparacao, agora), variantes, total.serie(),
                RegrasTeste.sugestoes(metricas, config, estoqueAtual, margemMinima()));
    }

    /** Mediana da categoria do produto: os outros testes abertos dela (calculados agora) e os encerrados. */
    private TesteMetricas.ComparacaoCategoria comparacaoDaCategoria(ProdutoInfo produto, EstoqueConfig config,
            Instant agora, Calculo proprio) {
        if (produto.categoria() == null) {
            return null;
        }
        List<ProdutoTeste> abertos = repository.findAbertos();
        List<ProdutoTeste> encerrados = repository.findEncerrados(AMOSTRA_CATEGORIA);
        Map<Long, ProdutoInfo> produtos = produtosDe(abertos, encerrados);
        List<Calculo> daCategoria = new ArrayList<>();
        daCategoria.add(proprio);
        for (ProdutoTeste t : abertos) {
            ProdutoInfo p = produtos.get(t.productId());
            if (p != null && !p.id().equals(produto.id()) && produto.categoria().equals(p.categoria())) {
                daCategoria.add(calcular(t, p, config, agora));
            }
        }
        for (ProdutoTeste t : encerrados) {
            ProdutoInfo p = produtos.get(t.productId());
            if (p != null && t.metricasSnapshot() != null && produto.categoria().equals(p.categoria())) {
                daCategoria.add(new Calculo(t, p, t.metricasSnapshot(), t.vereditoSugerido(), null, null));
            }
        }
        return comparacoes(daCategoria).get(produto.categoria());
    }

    // ── Montagem ────────────────────────────────────────────────────────────────────────────────

    private TesteVisoes.Resumo resumo(Calculo c, BigDecimal estoqueAtual, TesteMetricas.ComparacaoCategoria comp,
            Instant agora) {
        ProdutoTeste t = c.teste();
        ProdutoInfo p = c.produto();
        TesteMetricas metricas = comp == null ? c.metricas() : c.metricas().comCategoria(comp);
        return new TesteVisoes.Resumo(t, p.nome(), p.marca(), p.categoria(), p.imagemUrl(),
                t.diaAtual(agora.atZone(ZONA).toLocalDate(), ZONA), estoqueAtual, c.sugerido(), metricas);
    }

    /** Mediana de {@code tempoMedioDias} e {@code percent30d} por categoria; nula com menos de 2 testes. */
    static Map<String, TesteMetricas.ComparacaoCategoria> comparacoes(List<Calculo> calculos) {
        Map<String, List<TesteMetricas>> porCategoria = new HashMap<>();
        for (Calculo c : calculos) {
            if (c.produto().categoria() != null) {
                porCategoria.computeIfAbsent(c.produto().categoria(), k -> new ArrayList<>()).add(c.metricas());
            }
        }
        Map<String, TesteMetricas.ComparacaoCategoria> out = new HashMap<>();
        porCategoria.forEach((categoria, lista) -> {
            if (lista.size() >= 2) {
                out.put(categoria, new TesteMetricas.ComparacaoCategoria(categoria,
                        mediana(lista.stream().map(TesteMetricas::tempoMedioDias).toList()),
                        mediana(lista.stream().map(TesteMetricas::percent30d).toList()), lista.size()));
            }
        });
        return out;
    }

    private static BigDecimal mediana(List<BigDecimal> valores) {
        List<BigDecimal> v = valores.stream().filter(Objects::nonNull).sorted().toList();
        if (v.isEmpty()) {
            return null;
        }
        int n = v.size();
        return n % 2 == 1 ? v.get(n / 2) : v.get(n / 2 - 1).add(v.get(n / 2)).divide(BigDecimal.valueOf(2));
    }

    private static List<Calculo> ordenar(List<Calculo> calculos, TesteOrdem ordem) {
        if (ordem == null) {
            return calculos;
        }
        Comparator<Calculo> porPrazo = Comparator.comparing(c -> c.teste().fimPrevistoEm());
        Comparator<Calculo> comparador = switch (ordem) {
            case MAIS_RAPIDO -> Comparator.comparing((Calculo c) -> c.metricas().tempoMedioDias(),
                    Comparator.nullsLast(Comparator.naturalOrder()));
            case MAIS_LENTO -> Comparator.comparing((Calculo c) -> c.metricas().tempoMedioDias(),
                    Comparator.nullsFirst(Comparator.<BigDecimal>reverseOrder()));
            case PERCENT_VENDIDO -> Comparator.comparing((Calculo c) -> c.metricas().percentVendido(),
                    Comparator.nullsLast(Comparator.<BigDecimal>reverseOrder()));
            case PRAZO -> porPrazo;
        };
        return calculos.stream().sorted(comparador.thenComparing(porPrazo)).toList();
    }

    private TesteVisoes.Aviso aviso(ProdutoTeste t, ProdutoInfo p, TesteMetricas m) {
        boolean esgotou = m.esgotouEm() != null && m.esgotouEm().isBefore(t.venceEm(ZONA));
        if (esgotou) {
            long dias = RegrasTeste.diasInteiros(m.diasAteEsgotar());
            return new TesteVisoes.Aviso(t.sku(), p.nome() + " esgotou em " + dias + (dias == 1 ? " dia" : " dias"),
                    "aprovar e recomprar?", true, TesteVeredito.APROVADO);
        }
        long percent = m.percentVendido() == null ? 0
                : m.percentVendido().setScale(0, RoundingMode.HALF_UP).longValue();
        return new TesteVisoes.Aviso(t.sku(), "Teste de " + p.nome() + " terminou",
                "vendeu " + percent + "% em " + t.prazoTotal() + " dias · " + pergunta(t.vereditoSugerido()), false,
                t.vereditoSugerido() == null ? TesteVeredito.APROVADO : t.vereditoSugerido());
    }

    private static String pergunta(TesteVeredito sugerido) {
        if (sugerido == null) {
            return "Decidir?";
        }
        return switch (sugerido) {
            case APROVADO -> "Aprovar?";
            case OBSERVAR -> "Observar?";
            case REPROVADO -> "Reprovar?";
        };
    }

    /** Sino ({@code ESTOQUE}) para quem gerencia produtos; depois do commit. */
    private void enviarAvisos(List<TesteVisoes.Aviso> avisos) {
        try {
            Set<String> destinatarios = userRepository.findUsernamesByPermission(PERMISSAO);
            for (TesteVisoes.Aviso aviso : avisos) {
                String link = "/app/estoque/em-teste/" + aviso.sku();
                destinatarios.forEach(username -> notificationUseCase.notify(username, NotificationType.ESTOQUE,
                        aviso.titulo(), aviso.detalhe(), link));
            }
        } catch (RuntimeException ex) {
            log.error("produto_teste.aviso.falhou erro={}", ex.getMessage(), ex);
        }
    }

    private void desativar(ProdutoInfo produto, String username) {
        estoque.get().setProductActive(produto.sku(), false);
        Map<String, Object> auditoria = new LinkedHashMap<>();
        auditoria.put("sku", produto.sku());
        auditoria.put("motivo", "Teste reprovado: desativar ao zerar o estoque");
        auditar(AuditEvent.EventType.PRODUCT_DEACTIVATED, username, auditoria);
    }

    private void auditar(AuditEvent.EventType tipo, String username, Map<String, Object> detalhes) {
        Map<String, Object> semNulos = new LinkedHashMap<>();
        detalhes.forEach((k, v) -> {
            if (v != null) {
                semNulos.put(k, v);
            }
        });
        afterCommit.accumulate(AUDITORIA_BATCH, AuditEvent.of(tipo, username, semNulos),
                eventos -> eventos.forEach(auditPublisher::publish));
    }

    // ── Apoio ───────────────────────────────────────────────────────────────────────────────────

    private CalculadoraTeste.Parametros parametros(ProdutoTeste t, ProdutoInfo p, Map<String, BigDecimal> saldo,
            Instant ate) {
        return new CalculadoraTeste.Parametros(t.inicioEm(), t.loteFechadoEm(), ate, ZONA, p.custo(), saldo);
    }

    private Map<Long, ProdutoInfo> produtosDe(List<ProdutoTeste> abertos, List<ProdutoTeste> encerrados) {
        List<Long> ids = new ArrayList<>();
        abertos.forEach(t -> ids.add(t.productId()));
        encerrados.forEach(t -> ids.add(t.productId()));
        return dados.produtos(ids.stream().distinct().toList());
    }

    private BigDecimal margemMinima() {
        return systemConfig.getDecimal(MARGEM_MINIMA_KEY, MARGEM_MINIMA_PADRAO);
    }

    private static String observacao(TesteVisoes.Decisao d) {
        return d.observacao() == null || d.observacao().isBlank() ? null : d.observacao().trim();
    }

    private static BigDecimal soma(Map<String, BigDecimal> saldo) {
        return saldo == null ? BigDecimal.ZERO
                : saldo.values().stream().filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
