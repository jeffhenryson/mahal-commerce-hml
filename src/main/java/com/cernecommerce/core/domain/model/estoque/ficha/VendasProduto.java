package com.cernecommerce.core.domain.model.estoque.ficha;

import com.cernecommerce.core.domain.model.loja.DiaComercial;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Vendas da ficha rápida ({@code GET /estoque/products/{sku}/vendas}, fatia D2 do PROMPT_BACKEND_CRM_FICHAS).
 * Tudo já sem o reembolsado.
 *
 * @param anterior           a janela imediatamente anterior, de mesmo tamanho
 * @param semCadastroPercent unidades vendidas sem cliente identificado, de 0 a 100; nulo sem venda
 * @param topClientes        até 3, por total; vazio sem {@code CRM_CUSTOMER_READ}
 * @param cliente            a história inteira do cliente pedido; nulo sem {@code clienteId} ou sem permissão
 */
public record VendasProduto(LocalDate de, LocalDate ate, TotaisProduto totais, TotaisProduto anterior,
        SerieProduto serie, List<CanalProduto> canais, List<HorarioProduto> horarios,
        List<TopClienteProduto> topClientes, BigDecimal semCadastroPercent, List<CompradoJunto> compradoJunto,
        ClienteDoProduto cliente) {

    private static final int DIAS_POR_DIA = 31;
    private static final int DIAS_POR_SEMANA = 13 * 7;
    private static final int TOP_CLIENTES = 3;
    private static final BigDecimal CEM = BigDecimal.valueOf(100);

    /**
     * Uma linha vendida, já líquida do reembolso.
     *
     * @param customerId    nulo sem cliente no pedido
     * @param clienteNome   nulo sem cliente ou com cadastro excluído
     * @param custoUnitario o custo congelado na venda; nulo quando não havia
     */
    public record Linha(long pedidoId, Instant em, String canal, Long customerId, String clienteNome,
            BigDecimal unidades, BigDecimal receita, BigDecimal custoUnitario) {
    }

    /**
     * @param lucro          só das linhas com custo; nulo quando nenhuma tem, ou sem {@code ESTOQUE_COST_READ}
     * @param margemPercent  lucro sobre a receita das linhas com custo
     * @param receitaSemCusto a parte do faturamento fora do lucro e da margem
     */
    public record TotaisProduto(BigDecimal unidades, BigDecimal faturamento, BigDecimal lucro,
            BigDecimal margemPercent, BigDecimal receitaSemCusto, long pedidos) {

        static TotaisProduto de(Collection<Linha> linhas) {
            BigDecimal unidades = BigDecimal.ZERO;
            BigDecimal faturamento = BigDecimal.ZERO;
            BigDecimal comCusto = BigDecimal.ZERO;
            BigDecimal custo = BigDecimal.ZERO;
            boolean algumCusto = false;
            Set<Long> pedidos = new HashSet<>();
            for (Linha l : linhas) {
                unidades = unidades.add(l.unidades());
                faturamento = faturamento.add(l.receita());
                pedidos.add(l.pedidoId());
                if (l.custoUnitario() != null) {
                    algumCusto = true;
                    comCusto = comCusto.add(l.receita());
                    custo = custo.add(l.unidades().multiply(l.custoUnitario()));
                }
            }
            BigDecimal lucro = algumCusto ? reais(comCusto.subtract(custo)) : null;
            BigDecimal margem = lucro == null || comCusto.signum() <= 0 ? null
                    : lucro.multiply(CEM).divide(comCusto, 2, RoundingMode.HALF_UP);
            return new TotaisProduto(limpo(unidades), reais(faturamento), lucro, margem,
                    reais(faturamento.subtract(comCusto)), pedidos.size());
        }

        TotaisProduto semCusto() {
            return new TotaisProduto(unidades, faturamento, null, null, null, pedidos);
        }
    }

    public enum Granularidade { DIA, SEMANA, MES }

    public record SerieProduto(Granularidade granularidade, List<PontoProduto> pontos) {
    }

    /** @param inicio o dia, a segunda-feira ou o dia 1º; o primeiro pode cair antes de {@code de} */
    public record PontoProduto(LocalDate inicio, BigDecimal unidades, BigDecimal faturamento) {
    }

    public record CanalProduto(String canal, BigDecimal unidades, BigDecimal faturamento) {
    }

    public record HorarioProduto(int hora, BigDecimal unidades) {
    }

    public record TopClienteProduto(Long customerId, String nome, BigDecimal unidades, BigDecimal total,
            Instant ultimaCompraEm) {
    }

    /**
     * @param sku        o do produto pai, ou o da sessão
     * @param tipo       {@code PRODUTO}, {@code KIT} ou {@code SESSAO}
     * @param pedidos    pedidos deste produto em que o outro também veio
     * @param percentual sobre os pedidos deste produto, de 0 a 100
     */
    public record CompradoJunto(String sku, String nome, String imageUrl, ResumoProduto.Tipo tipo, long pedidos,
            BigDecimal percentual) {
    }

    /** @param vezes pedidos com o produto */
    public record ClienteDoProduto(String nome, long vezes, BigDecimal unidades, Instant ultimaCompraEm) {
    }

    /** Sem {@code ESTOQUE_COST_READ}. */
    public VendasProduto semCusto() {
        return new VendasProduto(de, ate, totais.semCusto(), anterior.semCusto(), serie, canais, horarios,
                topClientes, semCadastroPercent, compradoJunto, cliente);
    }

    /** Sem {@code CRM_CUSTOMER_READ}. */
    public VendasProduto semClientes() {
        return new VendasProduto(de, ate, totais, anterior, serie, canais, horarios, List.of(), semCadastroPercent,
                compradoJunto, null);
    }

    /** @param linhas as da janela {@code [de, ate]} e as da anterior; a data de cada uma decide onde entra */
    public static VendasProduto calcular(LocalDate de, LocalDate ate, DiaComercial dia, List<Linha> linhas,
            List<CompradoJunto> compradoJunto, ClienteDoProduto cliente) {
        Instant corte = dia.inicio(de);
        List<Linha> atuais = linhas.stream().filter(l -> !l.em().isBefore(corte)).toList();
        List<Linha> antes = linhas.stream().filter(l -> l.em().isBefore(corte)).toList();
        return new VendasProduto(de, ate, TotaisProduto.de(atuais), TotaisProduto.de(antes),
                serie(de, ate, dia, atuais), canais(atuais), horarios(dia, atuais), topClientes(atuais),
                semCadastro(atuais), List.copyOf(compradoJunto), cliente);
    }

    private static SerieProduto serie(LocalDate de, LocalDate ate, DiaComercial dia, List<Linha> linhas) {
        long dias = ChronoUnit.DAYS.between(de, ate) + 1;
        Granularidade g = dias <= DIAS_POR_DIA ? Granularidade.DIA
                : dias <= DIAS_POR_SEMANA ? Granularidade.SEMANA : Granularidade.MES;
        Map<LocalDate, BigDecimal[]> pontos = new LinkedHashMap<>();
        for (LocalDate p = inicioDoPonto(de, g); !p.isAfter(ate); p = proximo(p, g)) {
            pontos.put(p, new BigDecimal[] {BigDecimal.ZERO, BigDecimal.ZERO});
        }
        for (Linha l : linhas) {
            BigDecimal[] soma = pontos.get(inicioDoPonto(dia.diaDe(l.em()), g));
            if (soma != null) {
                soma[0] = soma[0].add(l.unidades());
                soma[1] = soma[1].add(l.receita());
            }
        }
        return new SerieProduto(g, pontos.entrySet().stream()
                .map(e -> new PontoProduto(e.getKey(), limpo(e.getValue()[0]), reais(e.getValue()[1]))).toList());
    }

    private static LocalDate inicioDoPonto(LocalDate d, Granularidade g) {
        return switch (g) {
            case DIA -> d;
            case SEMANA -> d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            case MES -> d.withDayOfMonth(1);
        };
    }

    private static LocalDate proximo(LocalDate d, Granularidade g) {
        return switch (g) {
            case DIA -> d.plusDays(1);
            case SEMANA -> d.plusWeeks(1);
            case MES -> d.plusMonths(1);
        };
    }

    private static List<CanalProduto> canais(List<Linha> linhas) {
        Map<String, List<Linha>> porCanal = new LinkedHashMap<>();
        linhas.forEach(l -> porCanal.computeIfAbsent(l.canal(), k -> new ArrayList<>()).add(l));
        return porCanal.entrySet().stream()
                .map(e -> new CanalProduto(e.getKey(), limpo(unidades(e.getValue())), reais(receita(e.getValue()))))
                .sorted(Comparator.comparing(CanalProduto::unidades).reversed()
                        .thenComparing(CanalProduto::canal))
                .toList();
    }

    /** Hora do relógio da loja, não a do dia comercial. */
    private static List<HorarioProduto> horarios(DiaComercial dia, List<Linha> linhas) {
        BigDecimal[] porHora = new BigDecimal[24];
        java.util.Arrays.fill(porHora, BigDecimal.ZERO);
        for (Linha l : linhas) {
            int h = l.em().atZone(dia.zona()).getHour();
            porHora[h] = porHora[h].add(l.unidades());
        }
        List<HorarioProduto> out = new ArrayList<>(24);
        for (int h = 0; h < 24; h++) {
            out.add(new HorarioProduto(h, limpo(porHora[h])));
        }
        return List.copyOf(out);
    }

    private static List<TopClienteProduto> topClientes(List<Linha> linhas) {
        Map<Long, List<Linha>> porCliente = new LinkedHashMap<>();
        linhas.stream().filter(l -> l.customerId() != null && l.clienteNome() != null)
                .forEach(l -> porCliente.computeIfAbsent(l.customerId(), k -> new ArrayList<>()).add(l));
        return porCliente.entrySet().stream()
                .map(e -> new TopClienteProduto(e.getKey(), e.getValue().get(0).clienteNome(),
                        limpo(unidades(e.getValue())), reais(receita(e.getValue())),
                        e.getValue().stream().map(Linha::em).max(Comparator.naturalOrder()).orElse(null)))
                .sorted(Comparator.comparing(TopClienteProduto::total).reversed()
                        .thenComparing(Comparator.comparing(TopClienteProduto::unidades).reversed())
                        .thenComparing(TopClienteProduto::customerId))
                .limit(TOP_CLIENTES)
                .toList();
    }

    private static BigDecimal semCadastro(List<Linha> linhas) {
        BigDecimal total = unidades(linhas);
        if (total.signum() <= 0) {
            return null;
        }
        return percentual(unidades(linhas.stream().filter(l -> l.customerId() == null).toList()), total);
    }

    /** De 0 a 100, com uma casa. */
    public static BigDecimal percentual(BigDecimal parte, BigDecimal total) {
        return total.signum() <= 0 ? null : parte.multiply(CEM).divide(total, 1, RoundingMode.HALF_UP);
    }

    private static BigDecimal unidades(Collection<Linha> linhas) {
        return linhas.stream().map(Linha::unidades).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static BigDecimal receita(Collection<Linha> linhas) {
        return linhas.stream().map(Linha::receita).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static BigDecimal reais(BigDecimal v) {
        return v.setScale(2, RoundingMode.HALF_UP);
    }

    /** Quantidade sem zeros à direita ({@code 7}, {@code 0.5}), como nas fichas do CRM. */
    public static BigDecimal limpo(BigDecimal v) {
        if (v == null) {
            return null;
        }
        BigDecimal s = v.stripTrailingZeros();
        return s.scale() < 0 ? s.setScale(0) : s;
    }
}
