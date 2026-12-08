package com.cernecommerce.core.service;

import com.cernecommerce.core.domain.exception.pedido.ClosedMonthGoalException;
import com.cernecommerce.core.domain.exception.pedido.InvalidReportPeriodException;
import com.cernecommerce.core.domain.exception.pedido.SalesGoalNotFoundException;
import com.cernecommerce.core.domain.model.crm.Customer;
import com.cernecommerce.core.domain.model.loja.DiaComercial;
import com.cernecommerce.core.domain.model.loja.HorarioLoja;
import com.cernecommerce.core.domain.model.pedido.SalesAnalytics;
import com.cernecommerce.core.domain.model.pedido.SalesAnalytics.CustomerSort;
import com.cernecommerce.core.domain.model.pedido.SalesAnalytics.PaidOrder;
import com.cernecommerce.core.domain.model.pedido.SalesChannel;
import com.cernecommerce.core.domain.model.pedido.SalesGoal;
import com.cernecommerce.core.ports.in.SalesAnalyticsUseCase;
import com.cernecommerce.core.ports.out.crm.CustomerRepository;
import com.cernecommerce.core.ports.out.loja.HorarioLojaRepository;
import com.cernecommerce.core.ports.out.pedido.SalesAnalyticsRepository;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Análise de Vendas (pendência 9). Agrupamentos por dia, hora, operador e cliente são feitos aqui, sobre
 * os pedidos pagos do período, no fuso da loja: SQL de data/hora com fuso é diferente em cada banco, e
 * o período tem teto de 366 dias, então o volume cabe em memória.
 */
public class SalesAnalyticsService implements SalesAnalyticsUseCase {

    static final ZoneId STORE_ZONE = ZoneId.of("America/Sao_Paulo");
    static final int MAX_PAGE_SIZE = 100;
    static final int MAX_SLOW_MOVERS = 100;

    /** Semanas anteriores que entram na média do mesmo dia da semana ("Hoje por hora"). */
    static final int SEMANAS_MEDIA_HORA = 4;
    static final int MAX_DIAS = 366;
    /** Teto do histórico de metas: 12 meses e os 12 anteriores, para o "vs. 12 meses anteriores". */
    static final int MAX_MESES_HISTORICO = 24;

    private final SalesAnalyticsRepository repository;
    private final CustomerRepository customerRepository;
    /** Nulo nos testes antigos: sem cadastro, todo dia conta como aberto. */
    private final HorarioLojaRepository horarioLojaRepository;
    private final Clock clock;

    public SalesAnalyticsService(SalesAnalyticsRepository repository, CustomerRepository customerRepository) {
        this(repository, customerRepository, null, Clock.systemUTC());
    }

    public SalesAnalyticsService(SalesAnalyticsRepository repository, CustomerRepository customerRepository,
            HorarioLojaRepository horarioLojaRepository) {
        this(repository, customerRepository, horarioLojaRepository, Clock.systemUTC());
    }

    SalesAnalyticsService(SalesAnalyticsRepository repository, CustomerRepository customerRepository, Clock clock) {
        this(repository, customerRepository, null, clock);
    }

    SalesAnalyticsService(SalesAnalyticsRepository repository, CustomerRepository customerRepository,
            HorarioLojaRepository horarioLojaRepository, Clock clock) {
        this.repository = repository;
        this.customerRepository = customerRepository;
        this.horarioLojaRepository = horarioLojaRepository;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public List<SalesAnalytics.HeatmapCell> heatmap(SalesChannel channel, String warehouseCode, Instant from,
            Instant to) {
        checkPeriod(from, to);
        // Dia da semana pelo dia comercial (01:30 de quarta é a noite de terça); a hora é a do relógio.
        DiaComercial dia = horario().diaComercial();
        Map<Integer, BigDecimal[]> cells = new HashMap<>();
        for (PaidOrder o : repository.paidOrders(name(channel), blank(warehouseCode), from, to)) {
            ZonedDateTime local = o.soldAt().atZone(STORE_ZONE);
            int key = dia.diaDe(o.soldAt()).getDayOfWeek().getValue() * 100 + local.getHour();
            BigDecimal[] acc = cells.computeIfAbsent(key, k -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
            acc[0] = acc[0].add(o.netAmount());
            acc[1] = acc[1].add(BigDecimal.ONE);
        }
        return cells.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(e -> new SalesAnalytics.HeatmapCell(e.getKey() / 100, e.getKey() % 100, e.getValue()[0],
                        e.getValue()[1].longValue()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<SalesAnalytics.PaymentMethodTotal> paymentMethods(SalesChannel channel, String warehouseCode,
            Instant from, Instant to) {
        checkPeriod(from, to);
        return repository.paymentTotals(name(channel), blank(warehouseCode), from, to).stream()
                .sorted(Comparator.comparing(SalesAnalytics.PaymentMethodTotal::amount).reversed())
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<SalesAnalytics.OperatorTotal> operators(SalesChannel channel, String warehouseCode, Instant from,
            Instant to) {
        checkPeriod(from, to);
        List<PaidOrder> orders = repository.paidOrders(name(channel), blank(warehouseCode), from, to);
        Map<Long, String> sessionOperator = repository.sessionOperators(orders.stream().map(PaidOrder::sessionId)
                .filter(Objects::nonNull).distinct().toList());
        // Chave = username do operador; null = pedido sem caixa (pago online).
        Map<String, BigDecimal[]> byOperator = new LinkedHashMap<>();
        for (PaidOrder o : orders) {
            String operator = o.sessionId() == null ? null : sessionOperator.get(o.sessionId());
            BigDecimal[] acc = byOperator.computeIfAbsent(operator,
                    k -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
            acc[0] = acc[0].add(o.netAmount());
            acc[1] = acc[1].add(BigDecimal.ONE);
        }
        Map<String, Long> userIds = repository.operatorUserIds(byOperator.keySet().stream()
                .filter(Objects::nonNull).toList());
        return byOperator.entrySet().stream()
                .map(e -> new SalesAnalytics.OperatorTotal(e.getKey() == null ? null : userIds.get(e.getKey()),
                        e.getKey(), e.getValue()[0], e.getValue()[1].longValue(),
                        average(e.getValue()[0], e.getValue()[1].longValue())))
                .sorted(Comparator.comparing(SalesAnalytics.OperatorTotal::revenue).reversed())
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public SalesAnalytics.CustomerRanking customers(SalesChannel channel, Instant from, Instant to, int page,
            int size, CustomerSort sort) {
        checkPeriod(from, to);
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new InvalidReportPeriodException("page >= 0 e size entre 1 e " + MAX_PAGE_SIZE);
        }
        List<PaidOrder> orders = repository.paidOrders(name(channel), null, from, to);
        Map<Long, List<PaidOrder>> byCustomer = orders.stream().filter(o -> o.customerId() != null)
                .collect(Collectors.groupingBy(PaidOrder::customerId));
        List<PaidOrder> anonymous = orders.stream().filter(o -> o.customerId() == null).toList();

        List<SalesAnalytics.CustomerTotal> all = new ArrayList<>();
        for (Map.Entry<Long, List<PaidOrder>> e : byCustomer.entrySet()) {
            BigDecimal revenue = sum(e.getValue());
            Instant last = e.getValue().stream().map(PaidOrder::soldAt).max(Comparator.naturalOrder()).orElse(null);
            all.add(new SalesAnalytics.CustomerTotal(e.getKey(), null, e.getValue().size(), revenue,
                    average(revenue, e.getValue().size()), last));
        }
        Comparator<SalesAnalytics.CustomerTotal> order = switch (sort == null ? CustomerSort.REVENUE : sort) {
            case ORDERS -> Comparator.comparingLong(SalesAnalytics.CustomerTotal::orders);
            case LAST_PURCHASE -> Comparator.comparing(SalesAnalytics.CustomerTotal::lastPurchaseAt);
            case REVENUE -> Comparator.comparing(SalesAnalytics.CustomerTotal::revenue);
        };
        all.sort(order.reversed().thenComparing(SalesAnalytics.CustomerTotal::customerId));

        int fromIndex = Math.min(page * size, all.size());
        List<SalesAnalytics.CustomerTotal> slice = all.subList(fromIndex, Math.min(fromIndex + size, all.size()));
        // Nome e final do telefone só da página.
        Map<Long, Customer> clientes = customerRepository.findByIds(slice.stream()
                        .map(SalesAnalytics.CustomerTotal::customerId).toList()).stream()
                .collect(Collectors.toMap(Customer::id, c -> c, (a, b) -> a));
        List<SalesAnalytics.CustomerTotal> content = slice.stream()
                .map(c -> {
                    Customer cliente = clientes.get(c.customerId());
                    return new SalesAnalytics.CustomerTotal(c.customerId(), cliente == null ? null : cliente.nome(),
                            c.orders(), c.revenue(), c.averageTicket(), c.lastPurchaseAt(),
                            cliente == null ? null : SalesAnalytics.CustomerTotal.ultimos4(cliente.contato()));
                })
                .toList();
        int totalPages = (int) Math.ceil(all.size() / (double) size);
        return new SalesAnalytics.CustomerRanking(content, page, size, all.size(), totalPages,
                new SalesAnalytics.AnonymousTotal(anonymous.size(), sum(anonymous)));
    }

    @Override
    @Transactional(readOnly = true)
    public List<SalesAnalytics.SlowMover> slowMovers(String warehouseCode, Instant from, Instant to,
            BigDecimal maxSold, int limit) {
        checkPeriod(from, to);
        if (warehouseCode == null || warehouseCode.isBlank()) {
            throw new IllegalArgumentException("warehouseCode é obrigatório");
        }
        if (limit < 1 || limit > MAX_SLOW_MOVERS) {
            throw new InvalidReportPeriodException("limit deve estar entre 1 e " + MAX_SLOW_MOVERS);
        }
        BigDecimal threshold = maxSold == null ? BigDecimal.ZERO : maxSold;
        if (threshold.signum() < 0) {
            throw new InvalidReportPeriodException("maxSold não pode ser negativo");
        }
        return repository.slowMovers(warehouseCode.trim(), from, to, threshold, limit);
    }

    @Override
    @Transactional(readOnly = true)
    public SalesGoal getGoal(YearMonth month) {
        return repository.findGoal(month).orElseThrow(() -> new SalesGoalNotFoundException(month));
    }

    @Override
    @Transactional
    public SalesAnalytics.GoalChange saveGoal(YearMonth month, BigDecimal amount, BigDecimal stretchAmount,
            String username, boolean confirmClosedMonth) {
        // Valida o valor antes da trava: meta inválida é 400 mesmo em mês fechado.
        SalesGoal nova = new SalesGoal(month, amount, stretchAmount, username, clock.instant());
        boolean fechado = travarMesFechado(month, confirmClosedMonth);
        SalesGoal anterior = repository.findGoal(month).orElse(null);
        return new SalesAnalytics.GoalChange(anterior, repository.saveGoal(nova), fechado);
    }

    @Override
    @Transactional
    public SalesAnalytics.GoalChange deleteGoal(YearMonth month, boolean confirmClosedMonth) {
        boolean fechado = travarMesFechado(month, confirmClosedMonth);
        SalesGoal anterior = repository.findGoal(month).orElseThrow(() -> new SalesGoalNotFoundException(month));
        repository.deleteGoal(month);
        return new SalesAnalytics.GoalChange(anterior, null, fechado);
    }

    /** Mês antes do mês do dia comercial de hoje está fechado; sem confirmação, 409. */
    private boolean travarMesFechado(YearMonth month, boolean confirmado) {
        boolean fechado = month.isBefore(YearMonth.from(horario().diaComercial().hoje(clock)));
        if (fechado && !confirmado) {
            throw new ClosedMonthGoalException(month);
        }
        return fechado;
    }

    @Override
    @Transactional(readOnly = true)
    public List<SalesAnalytics.MonthResult> goalHistory(YearMonth from, YearMonth to) {
        if (from == null || to == null || from.isAfter(to)) {
            throw new InvalidReportPeriodException("Período inválido: 'de' deve ser anterior ou igual a 'ate'");
        }
        if (ChronoUnit.MONTHS.between(from, to) + 1 > MAX_MESES_HISTORICO) {
            throw new InvalidReportPeriodException(
                    "O histórico de metas cobre no máximo " + MAX_MESES_HISTORICO + " meses");
        }
        DiaComercial diaComercial = horario().diaComercial();
        LocalDate hoje = diaComercial.hoje(clock);
        YearMonth corrente = YearMonth.from(hoje);

        // Uma leitura só, do 1º dia de 'from' até hoje (ou o fim de 'to'), agrupada por dia comercial.
        Map<LocalDate, BigDecimal> porDia = new HashMap<>();
        Map<YearMonth, long[]> pedidosPorMes = new HashMap<>();
        LocalDate primeiro = from.atDay(1);
        LocalDate ultimo = to.atEndOfMonth().isBefore(hoje) ? to.atEndOfMonth() : hoje;
        if (!primeiro.isAfter(ultimo)) {
            for (PaidOrder o : repository.paidOrders(null, null, diaComercial.inicio(primeiro),
                    diaComercial.fim(ultimo))) {
                LocalDate dia = diaComercial.diaDe(o.soldAt());
                porDia.merge(dia, o.netAmount(), BigDecimal::add);
                pedidosPorMes.computeIfAbsent(YearMonth.from(dia), m -> new long[1])[0]++;
            }
        }
        Map<YearMonth, SalesGoal> metas = repository.findGoals(from, to).stream()
                .collect(Collectors.toMap(SalesGoal::month, g -> g));

        List<SalesAnalytics.MonthResult> out = new ArrayList<>();
        for (YearMonth m = from; !m.isAfter(to); m = m.plusMonths(1)) {
            BigDecimal receita = BigDecimal.ZERO;
            LocalDate melhorDia = null;
            BigDecimal melhorValor = null;
            for (LocalDate d = m.atDay(1); !d.isAfter(m.atEndOfMonth()); d = d.plusDays(1)) {
                BigDecimal v = porDia.get(d);
                if (v == null) {
                    continue;
                }
                receita = receita.add(v);
                // Empate fica com o primeiro dia: o "melhor dia" não pula para o fim do mês sem motivo.
                if (melhorValor == null || v.compareTo(melhorValor) > 0) {
                    melhorDia = d;
                    melhorValor = v;
                }
            }
            long pedidos = pedidosPorMes.getOrDefault(m, new long[1])[0];
            SalesGoal meta = metas.get(m);
            out.add(new SalesAnalytics.MonthResult(m,
                    meta == null ? null : meta.amount(), meta == null ? null : meta.stretchAmount(),
                    meta == null ? null : meta.updatedBy(), meta == null ? null : meta.updatedAt(),
                    receita.setScale(2, RoundingMode.HALF_UP), pedidos,
                    pedidos == 0 ? BigDecimal.ZERO.setScale(2)
                            : receita.divide(BigDecimal.valueOf(pedidos), 2, RoundingMode.HALF_UP),
                    melhorDia, melhorValor == null ? null : melhorValor.setScale(2, RoundingMode.HALF_UP),
                    m.equals(corrente)));
        }
        return out;
    }

    @Override
    @Transactional(readOnly = true)
    public SalesAnalytics.GoalProgress goalProgress(YearMonth month) {
        HorarioLoja horario = horario();
        DiaComercial diaComercial = horario.diaComercial();
        LocalDate hoje = diaComercial.hoje(clock);
        LocalDate primeiro = month.atDay(1);
        LocalDate ultimo = month.atEndOfMonth();

        BigDecimal receita = BigDecimal.ZERO;
        long pedidos = 0;
        if (!primeiro.isAfter(hoje)) {
            LocalDate ate = ultimo.isBefore(hoje) ? ultimo : hoje;
            Instant inicio = diaComercial.inicio(primeiro);
            Instant fim = diaComercial.fim(ate);
            for (PaidOrder o : repository.paidOrders(null, null, inicio, fim)) {
                receita = receita.add(o.netAmount());
                pedidos++;
            }
        }

        int abertos = 0;
        int passados = 0;
        for (LocalDate d = primeiro; !d.isAfter(ultimo); d = d.plusDays(1)) {
            if (horario.abertaEm(d)) {
                abertos++;
                if (d.isBefore(hoje)) {
                    passados++;
                }
            }
        }

        SalesGoal meta = repository.findGoal(month).orElse(null);
        return new SalesAnalytics.GoalProgress(month, receita.setScale(2, RoundingMode.HALF_UP), pedidos,
                meta == null ? null : meta.amount(), meta == null ? null : meta.stretchAmount(),
                abertos, passados, abertos - passados);
    }

    /** Mesmo teto e mesmos erros do summary (400 INVALID_REPORT_PERIOD). */
    @Override
    @Transactional(readOnly = true)
    public List<SalesAnalytics.PaymentGroup> paymentGroups(SalesChannel channel, String warehouseCode,
            Instant from, Instant to) {
        checkPeriod(from, to);
        // Valor e pedidos distintos por grupo, e por grupo → método para o detalhe (ordem de chegada).
        Map<String, BigDecimal> valorGrupo = new LinkedHashMap<>();
        Map<String, Set<Long>> pedidosGrupo = new HashMap<>();
        Map<String, Map<String, BigDecimal>> valorMetodo = new HashMap<>();
        Map<String, Map<String, Set<Long>>> pedidosMetodo = new HashMap<>();
        Set<Long> trocoDescontado = new HashSet<>();
        for (SalesAnalytics.PaymentLine l : repository.paymentLines(name(channel), blank(warehouseCode), from, to)) {
            BigDecimal valor = l.amount() == null ? BigDecimal.ZERO : l.amount();
            // O troco sai do dinheiro, uma vez por pedido: a linha DINHEIRO grava o que foi entregue.
            if ("DINHEIRO".equals(l.method()) && "CAPTURED".equals(l.status()) && l.orderChange() != null
                    && l.orderChange().signum() > 0 && trocoDescontado.add(l.orderId())) {
                valor = valor.subtract(l.orderChange());
            }
            String grupo = grupoDoPagamento(l.method(), l.provider());
            valorGrupo.merge(grupo, valor, BigDecimal::add);
            valorMetodo.computeIfAbsent(grupo, g -> new LinkedHashMap<>()).merge(l.method(), valor, BigDecimal::add);
            Set<Long> doGrupo = pedidosGrupo.computeIfAbsent(grupo, g -> new HashSet<>());
            Set<Long> doMetodo = pedidosMetodo.computeIfAbsent(grupo, g -> new HashMap<>())
                    .computeIfAbsent(l.method(), m -> new HashSet<>());
            if (l.orderId() != null) {
                doGrupo.add(l.orderId());
                doMetodo.add(l.orderId());
            }
        }
        return valorGrupo.entrySet().stream()
                .map(e -> new SalesAnalytics.PaymentGroup(e.getKey(), rotuloDoGrupo(e.getKey()),
                        e.getValue().setScale(2, RoundingMode.HALF_UP), pedidosGrupo.get(e.getKey()).size(),
                        valorMetodo.get(e.getKey()).entrySet().stream()
                                .map(d -> new SalesAnalytics.PaymentGroupDetail(d.getKey(), rotuloDoMetodo(d.getKey()),
                                        d.getValue().setScale(2, RoundingMode.HALF_UP),
                                        pedidosMetodo.get(e.getKey()).get(d.getKey()).size()))
                                .sorted(Comparator.comparing(SalesAnalytics.PaymentGroupDetail::amount).reversed())
                                .toList()))
                .sorted(Comparator.comparing(SalesAnalytics.PaymentGroup::amount).reversed())
                .toList();
    }

    /**
     * Onde o fechamento confere o dinheiro: cobrança com operadora vai para a maquininha dela (crédito,
     * débito e Pix); sem operadora, cartão fica à parte e Pix (inclusive o online) vai para Pix.
     */
    static String grupoDoPagamento(String method, String provider) {
        if ("DINHEIRO".equals(method) || "MARCADO".equals(method)) {
            return method;
        }
        if (provider != null && !provider.isBlank()) {
            return "MAQUININHA_" + provider;
        }
        if ("CREDITO".equals(method) || "DEBITO".equals(method)) {
            return "CARTAO_SEM_MAQUININHA";
        }
        if ("PIX".equals(method) || "GATEWAY_PIX".equals(method)) {
            return "PIX";
        }
        return method;
    }

    static String rotuloDoGrupo(String grupo) {
        return switch (grupo) {
            case "MAQUININHA_INFINITYPAY" -> "Maquininha InfinitePay";
            case "MAQUININHA_CIELO" -> "Maquininha Cielo";
            case "CARTAO_SEM_MAQUININHA" -> "Cartão (maquininha não informada)";
            case "PIX" -> "Pix";
            case "DINHEIRO" -> "Dinheiro";
            case "MARCADO" -> "Marcado";
            default -> grupo.startsWith("MAQUININHA_") ? "Maquininha " + grupo.substring(11) : grupo;
        };
    }

    static String rotuloDoMetodo(String method) {
        return switch (method == null ? "" : method) {
            case "CREDITO" -> "Crédito";
            case "DEBITO" -> "Débito";
            case "PIX" -> "Pix";
            case "GATEWAY_PIX" -> "Pix online";
            case "DINHEIRO" -> "Dinheiro";
            case "MARCADO" -> "Marcado";
            default -> method;
        };
    }

    @Override
    @Transactional(readOnly = true)
    public SalesAnalytics.HourlyReport hourly(SalesChannel channel, LocalDate date) {
        HorarioLoja horario = horario();
        DiaComercial diaComercial = horario.diaComercial();
        LocalDate dia = date != null ? date : diaComercial.hoje(clock);
        Set<LocalDate> comparaveis = new HashSet<>();
        for (int i = 1; i <= SEMANAS_MEDIA_HORA; i++) {
            LocalDate anterior = dia.minusWeeks(i);
            if (horario.abertaEm(anterior)) {
                comparaveis.add(anterior);
            }
        }
        Instant from = diaComercial.inicio(dia.minusWeeks(SEMANAS_MEDIA_HORA));
        Instant to = diaComercial.fim(dia);

        BigDecimal[] receita = new BigDecimal[24];
        long[] pedidos = new long[24];
        BigDecimal[] receitaComparavel = new BigDecimal[24];
        long[] pedidosComparaveis = new long[24];
        java.util.Arrays.fill(receita, BigDecimal.ZERO);
        java.util.Arrays.fill(receitaComparavel, BigDecimal.ZERO);
        for (PaidOrder o : repository.paidOrders(name(channel), null, from, to)) {
            ZonedDateTime local = o.soldAt().atZone(STORE_ZONE);
            int h = local.getHour();
            LocalDate d = diaComercial.diaDe(o.soldAt());
            if (d.equals(dia)) {
                receita[h] = receita[h].add(o.netAmount());
                pedidos[h]++;
            } else if (comparaveis.contains(d)) {
                receitaComparavel[h] = receitaComparavel[h].add(o.netAmount());
                pedidosComparaveis[h]++;
            }
        }
        int n = comparaveis.size();
        List<SalesAnalytics.HourlyPoint> horas = new ArrayList<>(24);
        for (int h = 0; h < 24; h++) {
            BigDecimal media = n == 0 ? null
                    : receitaComparavel[h].divide(BigDecimal.valueOf(n), 2, RoundingMode.HALF_UP);
            BigDecimal mediaPedidos = n == 0 ? null
                    : BigDecimal.valueOf(pedidosComparaveis[h]).divide(BigDecimal.valueOf(n), 2, RoundingMode.HALF_UP);
            horas.add(new SalesAnalytics.HourlyPoint(h, receita[h].setScale(2, RoundingMode.HALF_UP), pedidos[h],
                    media, mediaPedidos));
        }
        return new SalesAnalytics.HourlyReport(dia, horario.abertaEm(dia), horario.motivoFechado(dia).orElse(null),
                n, horas);
    }

    @Override
    @Transactional(readOnly = true)
    public List<SalesAnalytics.DailyPoint> daily(SalesChannel channel, String warehouseCode, LocalDate from,
            LocalDate to) {
        if (from == null || to == null || from.isAfter(to)) {
            throw new InvalidReportPeriodException("'from' e 'to' são obrigatórios, e 'from' não pode ser depois de 'to'");
        }
        if (ChronoUnit.DAYS.between(from, to) >= MAX_DIAS) {
            throw new InvalidReportPeriodException("Período máximo de " + MAX_DIAS + " dias");
        }
        HorarioLoja horario = horario();
        DiaComercial diaComercial = horario.diaComercial();
        Instant inicio = diaComercial.inicio(from);
        Instant fim = diaComercial.fim(to);
        Map<LocalDate, BigDecimal[]> porDia = new HashMap<>();
        for (PaidOrder o : repository.paidOrders(name(channel), blank(warehouseCode), inicio, fim)) {
            BigDecimal[] acc = porDia.computeIfAbsent(diaComercial.diaDe(o.soldAt()),
                    d -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
            acc[0] = acc[0].add(o.netAmount());
            acc[1] = acc[1].add(BigDecimal.ONE);
        }
        List<SalesAnalytics.DailyPoint> dias = new ArrayList<>();
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
            BigDecimal[] acc = porDia.getOrDefault(d, new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
            dias.add(new SalesAnalytics.DailyPoint(d, acc[0].setScale(2, RoundingMode.HALF_UP), acc[1].longValue(),
                    horario.abertaEm(d), horario.motivoFechado(d).orElse(null)));
        }
        return dias;
    }

    private HorarioLoja horario() {
        HorarioLoja h = horarioLojaRepository == null ? null : horarioLojaRepository.carregar();
        return h == null ? HorarioLoja.semCadastro() : h;
    }

    static void checkPeriod(Instant from, Instant to) {
        OrderReportService.checkPeriod(from, to);
    }

    private static BigDecimal sum(List<PaidOrder> orders) {
        return orders.stream().map(PaidOrder::netAmount).reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
    }

    private static BigDecimal average(BigDecimal total, long count) {
        return count == 0 ? BigDecimal.ZERO.setScale(2)
                : total.divide(BigDecimal.valueOf(count), 2, RoundingMode.HALF_UP);
    }

    private static String name(SalesChannel channel) {
        return channel == null ? null : channel.name();
    }

    private static String blank(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
