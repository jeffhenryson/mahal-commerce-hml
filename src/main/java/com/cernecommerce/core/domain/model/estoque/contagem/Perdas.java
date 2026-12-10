package com.cernecommerce.core.domain.model.estoque.contagem;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * O que as contagens aprovadas tiraram do estoque (PROMPT_BACKEND_CAIXAS_CONTAGEM §2.7). Custo, venda e unidades são
 * positivos: é quanto se perdeu. Sobra não abate perda.
 *
 * <p><b>Turno e operador</b> dizem quem estava no caixa entre a contagem anterior do SKU e esta, não quem causou a
 * perda. Cada perda é dividida pelo tempo de cada sessão nesse intervalo. Sem contagem anterior não há intervalo: a
 * perda fica nos totais e fora destes dois blocos.</p>
 *
 * @param productsWithoutCost quantos SKUs têm perda sem custo conhecido: {@code totalCost} está menor que o real
 */
public record Perdas(BigDecimal totalCost, BigDecimal totalSale, List<PorDia> byPeriod, List<PorProduto> topProducts,
        List<PorCategoria> byCategory, List<PorTurno> byShift, List<PorOperador> byOperator,
        List<CaixaPerdida> lostBoxes, int productsWithoutCost) {

    static final int TOP_PRODUTOS = 10;
    /** Sessão de caixa mais longa que isto foi esquecida aberta: só as primeiras horas contam. */
    static final Duration SESSAO_MAXIMA = Duration.ofHours(16);

    /**
     * Um item aprovado com diferença para menos.
     *
     * @param semCusto a foto não tinha custo para o que faltou: {@code cost} está menor que o real
     * @param at    quando o gerente aprovou (o dia da perda)
     * @param desde contagem anterior do SKU no depósito; nulo na primeira
     * @param ate   quando esta contagem contou o SKU
     */
    public record Perda(Long warehouseId, String sku, String productName, Long categoryId, String categoryName,
            BigDecimal units, BigDecimal cost, BigDecimal sale, boolean semCusto, Instant at, Instant desde,
            Instant ate) {
    }

    /** Uma sessão do caixa; {@code fim} nulo = ainda aberta. */
    public record Sessao(Long warehouseId, String operador, Instant inicio, Instant fim) {
    }

    public record PorDia(LocalDate date, BigDecimal cost, BigDecimal sale) {
    }

    /** {@code times}: em quantas contagens o produto faltou. */
    public record PorProduto(String sku, String productName, BigDecimal units, BigDecimal cost, BigDecimal sale,
            int times) {
    }

    public record PorCategoria(Long categoryId, String name, BigDecimal units, BigDecimal cost) {
    }

    public record PorTurno(Turno shift, BigDecimal cost) {
    }

    public record PorOperador(String username, BigDecimal cost, BigDecimal units) {
    }

    public record CaixaPerdida(String code, String sku, String productName, int units, Instant lostAt, Long countId) {
    }

    /** @param zona fuso da loja: {@code byPeriod} é o dia do calendário dela */
    public static Perdas apurar(List<Perda> perdas, List<Sessao> sessoes, List<CaixaPerdida> caixas, ZoneId zona) {
        Map<Turno, BigDecimal> turnos = new EnumMap<>(Turno.class);
        Map<String, BigDecimal> custoDoOperador = new HashMap<>();
        Map<String, BigDecimal> unidadesDoOperador = new HashMap<>();
        for (Perda p : perdas) {
            ratear(p, sessoes, zona, turnos, custoDoOperador, unidadesDoOperador);
        }
        return new Perdas(soma(perdas, Perda::cost), soma(perdas, Perda::sale), porDia(perdas, zona),
                porProduto(perdas), porCategoria(perdas),
                turnos.entrySet().stream().map(e -> new PorTurno(e.getKey(), centavos(e.getValue())))
                        .sorted(Comparator.comparing(PorTurno::cost).reversed()).toList(),
                custoDoOperador.entrySet().stream()
                        .map(e -> new PorOperador(e.getKey(), centavos(e.getValue()),
                                unidadesDoOperador.get(e.getKey()).setScale(3, RoundingMode.HALF_UP)))
                        .sorted(Comparator.comparing(PorOperador::cost).reversed()
                                .thenComparing(PorOperador::username)).toList(),
                List.copyOf(caixas),
                (int) perdas.stream().filter(Perda::semCusto).map(Perda::sku).distinct().count());
    }

    private record Trecho(String operador, Turno turno, long segundos) {
    }

    private static void ratear(Perda p, List<Sessao> sessoes, ZoneId zona, Map<Turno, BigDecimal> turnos,
            Map<String, BigDecimal> custoDoOperador, Map<String, BigDecimal> unidadesDoOperador) {
        if (p.desde() == null || p.ate() == null) {
            return;
        }
        List<Trecho> trechos = new ArrayList<>();
        for (Sessao s : sessoes) {
            if (s.warehouseId().equals(p.warehouseId())) {
                Instant limite = s.inicio().plus(SESSAO_MAXIMA);
                Instant fim = s.fim() == null || s.fim().isAfter(limite) ? limite : s.fim();
                partirPorTurno(s.operador(), maior(s.inicio(), p.desde()), menor(fim, p.ate()), zona, trechos);
            }
        }
        long total = trechos.stream().mapToLong(Trecho::segundos).sum();
        if (total == 0) {
            return;
        }
        for (Trecho t : trechos) {
            BigDecimal parte = BigDecimal.valueOf(t.segundos()).divide(BigDecimal.valueOf(total), 12,
                    RoundingMode.HALF_UP);
            turnos.merge(t.turno(), p.cost().multiply(parte), BigDecimal::add);
            custoDoOperador.merge(t.operador(), p.cost().multiply(parte), BigDecimal::add);
            unidadesDoOperador.merge(t.operador(), p.units().multiply(parte), BigDecimal::add);
        }
    }

    /** Corta {@code [de, ate)} nas viradas de turno (0h, 6h, 12h, 18h locais). */
    private static void partirPorTurno(String operador, Instant de, Instant ate, ZoneId zona, List<Trecho> out) {
        Instant inicio = de;
        while (inicio.isBefore(ate)) {
            ZonedDateTime local = inicio.atZone(zona);
            Instant virada = local.toLocalDate().atStartOfDay()
                    .plusHours((local.getHour() / Turno.HORAS + 1L) * Turno.HORAS).atZone(zona).toInstant();
            Instant fim = menor(virada, ate);
            out.add(new Trecho(operador, Turno.de(local.toLocalTime()), Duration.between(inicio, fim).toSeconds()));
            inicio = fim;
        }
    }

    private static List<PorDia> porDia(List<Perda> perdas, ZoneId zona) {
        Map<LocalDate, List<Perda>> dias = perdas.stream().collect(Collectors.groupingBy(
                p -> LocalDate.ofInstant(p.at(), zona), TreeMap::new, Collectors.toList()));
        return dias.entrySet().stream()
                .map(e -> new PorDia(e.getKey(), soma(e.getValue(), Perda::cost), soma(e.getValue(), Perda::sale)))
                .toList();
    }

    private static List<PorProduto> porProduto(List<Perda> perdas) {
        Map<String, List<Perda>> skus = perdas.stream()
                .collect(Collectors.groupingBy(Perda::sku, LinkedHashMap::new, Collectors.toList()));
        return skus.entrySet().stream()
                .map(e -> new PorProduto(e.getKey(), e.getValue().getFirst().productName(),
                        soma(e.getValue(), Perda::units), soma(e.getValue(), Perda::cost),
                        soma(e.getValue(), Perda::sale), e.getValue().size()))
                .sorted(Comparator.comparing(PorProduto::cost).reversed().thenComparing(PorProduto::sku))
                .limit(TOP_PRODUTOS).toList();
    }

    private static List<PorCategoria> porCategoria(List<Perda> perdas) {
        // computeIfAbsent em vez de groupingBy: a chave pode ser nula (produto sem categoria), e groupingBy não aceita.
        Map<Long, List<Perda>> categorias = new LinkedHashMap<>();
        perdas.forEach(p -> categorias.computeIfAbsent(p.categoryId(), k -> new ArrayList<>()).add(p));
        return categorias.entrySet().stream()
                .map(e -> new PorCategoria(e.getKey(), e.getValue().getFirst().categoryName(),
                        soma(e.getValue(), Perda::units), soma(e.getValue(), Perda::cost)))
                .sorted(Comparator.comparing(PorCategoria::cost).reversed().thenComparing(PorCategoria::name))
                .toList();
    }

    private static BigDecimal soma(Collection<Perda> perdas, Function<Perda, BigDecimal> valor) {
        return perdas.stream().map(valor).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static BigDecimal centavos(BigDecimal v) {
        return v.setScale(2, RoundingMode.HALF_UP);
    }

    private static Instant maior(Instant a, Instant b) {
        return a.isAfter(b) ? a : b;
    }

    private static Instant menor(Instant a, Instant b) {
        return a.isBefore(b) ? a : b;
    }
}
