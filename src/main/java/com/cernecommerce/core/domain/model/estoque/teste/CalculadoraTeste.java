package com.cernecommerce.core.domain.model.estoque.teste;

import java.math.BigDecimal;
import java.math.MathContext;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Métricas de um teste a partir das movimentações do produto (PROMPT_BACKEND_PRODUTOS_EM_TESTE §2). Pura: recebe
 * as movimentações já classificadas e devolve os números, sem banco.
 *
 * <p><b>FIFO, por SKU:</b> as unidades do lote formam uma fila por data de entrada. Cada unidade vendida casa
 * com a mais antiga da fila, e o tempo dela é {@code venda − entrada}. A devolução desfaz a venda mais recente da
 * mesma origem (pedido/comanda): a unidade volta para a fila com a data de entrada original e sai da média. A
 * saída fora de venda consome a unidade mais antiga sem gerar tempo. Venda sem unidade na fila (saldo de antes
 * do teste) casa com o início do teste.</p>
 *
 * <p><b>Sem entrada:</b> SKU que não teve entrada no lote usa o saldo que tinha no início (saldo atual menos o que
 * se moveu depois) como uma entrada no início do teste — o "saldo atual" do prompt para produto sem entrada.</p>
 */
public final class CalculadoraTeste {

    static final MathContext MC = MathContext.DECIMAL64;
    private static final BigDecimal SEGUNDOS_DIA = BigDecimal.valueOf(86_400);
    private static final BigDecimal SEGUNDOS_HORA = BigDecimal.valueOf(3_600);
    private static final BigDecimal CEM = BigDecimal.valueOf(100);
    private static final BigDecimal SETE = BigDecimal.valueOf(7);
    private static final BigDecimal DOIS = BigDecimal.valueOf(2);
    private static final Duration TRINTA_DIAS = Duration.ofDays(30);
    /** Teto de pontos da série (um teste de dois anos já é absurdo). */
    private static final int MAX_DIAS_SERIE = 731;

    private CalculadoraTeste() {
    }

    /**
     * @param inicio      início do teste
     * @param loteAte     fim (exclusivo) da janela das entradas do lote; nulo = sem fim (teste nunca fechou)
     * @param ate         até onde contam vendas e saídas: agora, ou o instante em que os números congelaram
     * @param zona        fuso dos dias ({@code America/Sao_Paulo})
     * @param custoPadrao {@code cost_price} do produto, para a entrada sem custo
     * @param saldoAtual  saldo atual da loja por SKU (soma dos depósitos), para o SKU sem entrada
     */
    public record Parametros(Instant inicio, Instant loteAte, Instant ate, ZoneId zona, BigDecimal custoPadrao,
            Map<String, BigDecimal> saldoAtual) {

        public Parametros {
            Objects.requireNonNull(inicio, "inicio");
            Objects.requireNonNull(ate, "ate");
            Objects.requireNonNull(zona, "zona");
            saldoAtual = saldoAtual == null ? Map.of() : saldoAtual;
        }
    }

    public record Resultado(TesteMetricas metricas, List<TesteSerieDia> serie) {
    }

    private static final class Unidade {
        final Instant entrada;
        BigDecimal qtd;
        final BigDecimal custo;

        Unidade(Instant entrada, BigDecimal qtd, BigDecimal custo) {
            this.entrada = entrada;
            this.qtd = qtd;
            this.custo = custo;
        }
    }

    private static final class Peca {
        final Instant entrada;
        final Instant saida;
        BigDecimal qtd;
        final BigDecimal custo;
        final BigDecimal preco;
        final Long pedidoId;
        final BigDecimal pedidoTotal;

        Peca(Instant entrada, Instant saida, BigDecimal qtd, BigDecimal custo, BigDecimal preco, Long pedidoId,
                BigDecimal pedidoTotal) {
            this.entrada = entrada;
            this.saida = saida;
            this.qtd = qtd;
            this.custo = custo;
            this.preco = preco;
            this.pedidoId = pedidoId;
            this.pedidoTotal = pedidoTotal;
        }

        BigDecimal dias() {
            return entre(entrada, saida);
        }

        static BigDecimal entre(Instant de, Instant ate) {
            return BigDecimal.valueOf(Duration.between(de, ate).getSeconds()).divide(SEGUNDOS_DIA, MC);
        }
    }

    /** Variação do lote, das vendas e das saídas fora de venda num instante (série, metade, esgotou). */
    private record Evento(Instant em, BigDecimal lote, BigDecimal vendidos, BigDecimal fora) {
    }

    public static Resultado calcular(List<MovimentoTeste> movimentos, Parametros p) {
        List<MovimentoTeste> ordenados = movimentos.stream()
                .filter(m -> m.em() != null && !m.em().isBefore(p.inicio()))
                .filter(m -> m.quantidade() != null && m.quantidade().signum() > 0)
                .sorted(Comparator.comparing(MovimentoTeste::em))
                .toList();

        List<MovimentoTeste> efetivos = new ArrayList<>(lotesSemEntrada(ordenados, p));
        for (MovimentoTeste m : ordenados) {
            if (m.classe() == MovimentoTeste.Classe.LOTE) {
                if (p.loteAte() == null || m.em().isBefore(p.loteAte())) {
                    if (!m.em().isAfter(p.ate())) {
                        efetivos.add(m);
                    }
                }
            } else if (!m.em().isAfter(p.ate())) {
                efetivos.add(m);
            }
        }

        Map<String, List<Unidade>> filas = new HashMap<>();
        Map<String, Deque<Peca>> porOrigem = new HashMap<>();
        List<Peca> pecas = new ArrayList<>();
        List<Evento> eventos = new ArrayList<>();
        BigDecimal lote = BigDecimal.ZERO;
        BigDecimal fora = BigDecimal.ZERO;
        BigDecimal devolvidos = BigDecimal.ZERO;
        BigDecimal custoLote = BigDecimal.ZERO;
        BigDecimal loteComCusto = BigDecimal.ZERO;

        for (MovimentoTeste m : efetivos) {
            List<Unidade> fila = filas.computeIfAbsent(m.sku(), k -> new ArrayList<>());
            switch (m.classe()) {
                case LOTE -> {
                    BigDecimal custo = m.custoUnitario() != null ? m.custoUnitario() : p.custoPadrao();
                    inserirOrdenado(fila, new Unidade(m.em(), m.quantidade(), custo));
                    lote = lote.add(m.quantidade());
                    if (custo != null) {
                        custoLote = custoLote.add(custo.multiply(m.quantidade()));
                        loteComCusto = loteComCusto.add(m.quantidade());
                    }
                    eventos.add(new Evento(m.em(), m.quantidade(), BigDecimal.ZERO, BigDecimal.ZERO));
                }
                case VENDA -> {
                    BigDecimal falta = m.quantidade();
                    while (falta.signum() > 0) {
                        Peca peca;
                        if (fila.isEmpty()) {
                            peca = new Peca(p.inicio(), m.em(), falta, p.custoPadrao(), m.precoUnitario(),
                                    m.pedidoId(), m.pedidoTotal());
                        } else {
                            Unidade u = fila.get(0);
                            BigDecimal leva = u.qtd.min(falta);
                            peca = new Peca(u.entrada, m.em(), leva, u.custo, m.precoUnitario(), m.pedidoId(),
                                    m.pedidoTotal());
                            u.qtd = u.qtd.subtract(leva);
                            if (u.qtd.signum() <= 0) {
                                fila.remove(0);
                            }
                        }
                        falta = falta.subtract(peca.qtd);
                        pecas.add(peca);
                        if (m.origem() != null) {
                            porOrigem.computeIfAbsent(m.sku() + "|" + m.origem(), k -> new ArrayDeque<>())
                                    .addLast(peca);
                        }
                    }
                    eventos.add(new Evento(m.em(), BigDecimal.ZERO, m.quantidade(), BigDecimal.ZERO));
                }
                case DEVOLUCAO -> {
                    Deque<Peca> vendas = m.origem() == null ? null : porOrigem.get(m.sku() + "|" + m.origem());
                    BigDecimal falta = m.quantidade();
                    BigDecimal desfeito = BigDecimal.ZERO;
                    while (vendas != null && !vendas.isEmpty() && falta.signum() > 0) {
                        Peca peca = vendas.peekLast();
                        BigDecimal volta = peca.qtd.min(falta);
                        peca.qtd = peca.qtd.subtract(volta);
                        if (peca.qtd.signum() <= 0) {
                            vendas.removeLast();
                        }
                        inserirOrdenado(fila, new Unidade(peca.entrada, volta, peca.custo));
                        falta = falta.subtract(volta);
                        desfeito = desfeito.add(volta);
                    }
                    // Devolução de venda que não é do teste (anterior ao início) não mexe em nada.
                    if (desfeito.signum() > 0) {
                        devolvidos = devolvidos.add(desfeito);
                        eventos.add(new Evento(m.em(), BigDecimal.ZERO, desfeito.negate(), BigDecimal.ZERO));
                    }
                }
                case FORA_DE_VENDA -> {
                    BigDecimal falta = m.quantidade();
                    while (!fila.isEmpty() && falta.signum() > 0) {
                        Unidade u = fila.get(0);
                        BigDecimal leva = u.qtd.min(falta);
                        u.qtd = u.qtd.subtract(leva);
                        if (u.qtd.signum() <= 0) {
                            fila.remove(0);
                        }
                        falta = falta.subtract(leva);
                    }
                    fora = fora.add(m.quantidade());
                    eventos.add(new Evento(m.em(), BigDecimal.ZERO, BigDecimal.ZERO, m.quantidade()));
                }
            }
        }

        List<Peca> vendidas = pecas.stream().filter(x -> x.qtd.signum() > 0).toList();
        BigDecimal vendidos = soma(vendidas.stream().map(x -> x.qtd).toList());
        BigDecimal restantes = lote.subtract(vendidos).subtract(fora).max(BigDecimal.ZERO);
        BigDecimal percent = percentual(vendidos, lote);

        // Tempos FIFO.
        BigDecimal medio = null;
        BigDecimal mediano = null;
        BigDecimal maisLenta = null;
        Instant primeira = null;
        BigDecimal horasPrimeira = null;
        if (vendidos.signum() > 0) {
            BigDecimal somaPonderada = BigDecimal.ZERO;
            for (Peca x : vendidas) {
                somaPonderada = somaPonderada.add(x.dias().multiply(x.qtd));
            }
            medio = somaPonderada.divide(vendidos, MC);
            List<Peca> porTempo = vendidas.stream().sorted(Comparator.comparing(Peca::dias)).toList();
            mediano = mediana(porTempo, vendidos);
            maisLenta = porTempo.get(porTempo.size() - 1).dias();
            primeira = vendidas.stream().map(x -> x.saida).min(Comparator.naturalOrder()).orElseThrow();
            horasPrimeira = BigDecimal.valueOf(Duration.between(p.inicio(), primeira).getSeconds())
                    .divide(SEGUNDOS_HORA, MC);
        }

        // Linha do tempo: metade, esgotou.
        Instant metade = null;
        Instant esgotouCandidato = null;
        BigDecimal metadeAlvo = lote.divide(DOIS, MC);
        BigDecimal loteAcum = BigDecimal.ZERO;
        BigDecimal vendAcum = BigDecimal.ZERO;
        BigDecimal foraAcum = BigDecimal.ZERO;
        for (Evento e : eventos) {
            loteAcum = loteAcum.add(e.lote());
            vendAcum = vendAcum.add(e.vendidos());
            foraAcum = foraAcum.add(e.fora());
            if (metade == null && lote.signum() > 0 && vendAcum.signum() > 0 && vendAcum.compareTo(metadeAlvo) >= 0) {
                metade = e.em();
            }
            boolean zerou = loteAcum.signum() > 0 && loteAcum.subtract(vendAcum).subtract(foraAcum).signum() <= 0;
            if (zerou && esgotouCandidato == null) {
                esgotouCandidato = e.em();
            } else if (!zerou) {
                esgotouCandidato = null;
            }
        }
        Instant esgotou = lote.signum() > 0 && restantes.signum() == 0 ? esgotouCandidato : null;
        BigDecimal diasAteEsgotar = esgotou == null ? null : Peca.entre(p.inicio(), esgotou);

        Instant limite30 = p.inicio().plus(TRINTA_DIAS);
        BigDecimal percent30d = null;
        if (!p.ate().isBefore(limite30) || esgotou != null) {
            percent30d = percentual(soma(vendidas.stream().filter(x -> x.saida.isBefore(limite30))
                    .map(x -> x.qtd).toList()), lote);
        }

        BigDecimal diasTeste = Peca.entre(p.inicio(), p.ate()).max(BigDecimal.ONE);
        BigDecimal ritmo = vendidos.divide(diasTeste, MC).multiply(SETE, MC);
        BigDecimal projecao = vendidos.signum() > 0 && restantes.signum() > 0
                ? restantes.divide(ritmo.divide(SETE, MC), MC) : null;

        BigDecimal receita = BigDecimal.ZERO;
        BigDecimal custo = BigDecimal.ZERO;
        Map<Long, BigDecimal> pedidos = new LinkedHashMap<>();
        for (Peca x : vendidas) {
            if (x.preco != null) {
                receita = receita.add(x.preco.multiply(x.qtd));
            }
            if (x.custo != null) {
                custo = custo.add(x.custo.multiply(x.qtd));
            }
            if (x.pedidoId != null && x.pedidoTotal != null) {
                pedidos.putIfAbsent(x.pedidoId, x.pedidoTotal);
            }
        }
        BigDecimal lucro = receita.subtract(custo);
        BigDecimal margem = receita.signum() > 0 ? lucro.divide(receita, MC).multiply(CEM, MC) : null;
        BigDecimal ticket = pedidos.isEmpty() ? null
                : soma(List.copyOf(pedidos.values())).divide(BigDecimal.valueOf(pedidos.size()), MC);
        BigDecimal custoMedio = loteComCusto.signum() > 0 ? custoLote.divide(loteComCusto, MC) : p.custoPadrao();

        TesteMetricas metricas = new TesteMetricas(lote, vendidos, restantes, fora, devolvidos, percent, percent30d,
                primeira, horasPrimeira, medio, mediano, maisLenta, metade, esgotou, diasAteEsgotar, ritmo, projecao,
                receita, custo, lucro, margem, ticket, custoMedio, null);
        return new Resultado(metricas, serie(eventos, p));
    }

    /** Entrada sintética no início para o SKU sem entrada no lote: o saldo que ele tinha no início. */
    private static List<MovimentoTeste> lotesSemEntrada(List<MovimentoTeste> ordenados, Parametros p) {
        Set<String> comEntrada = new HashSet<>();
        for (MovimentoTeste m : ordenados) {
            if (m.classe() == MovimentoTeste.Classe.LOTE && (p.loteAte() == null || m.em().isBefore(p.loteAte()))) {
                comEntrada.add(m.sku());
            }
        }
        Set<String> skus = new LinkedHashSet<>(p.saldoAtual().keySet());
        ordenados.forEach(m -> skus.add(m.sku()));
        List<MovimentoTeste> sinteticos = new ArrayList<>();
        for (String sku : skus) {
            if (comEntrada.contains(sku)) {
                continue;
            }
            BigDecimal delta = BigDecimal.ZERO;
            for (MovimentoTeste m : ordenados) {
                if (!m.sku().equals(sku)) {
                    continue;
                }
                delta = switch (m.classe()) {
                    case LOTE, DEVOLUCAO -> delta.add(m.quantidade());
                    case VENDA, FORA_DE_VENDA -> delta.subtract(m.quantidade());
                };
            }
            BigDecimal inicial = p.saldoAtual().getOrDefault(sku, BigDecimal.ZERO).subtract(delta);
            if (inicial.signum() > 0) {
                sinteticos.add(MovimentoTeste.lote(sku, p.inicio(), inicial, p.custoPadrao()));
            }
        }
        return sinteticos;
    }

    private static List<TesteSerieDia> serie(List<Evento> eventos, Parametros p) {
        List<TesteSerieDia> out = new ArrayList<>();
        LocalDate dia = p.inicio().atZone(p.zona()).toLocalDate();
        LocalDate ultimo = p.ate().atZone(p.zona()).toLocalDate();
        int i = 0;
        BigDecimal lote = BigDecimal.ZERO;
        BigDecimal vend = BigDecimal.ZERO;
        BigDecimal fora = BigDecimal.ZERO;
        while (!dia.isAfter(ultimo) && out.size() < MAX_DIAS_SERIE) {
            Instant fimDoDia = dia.plusDays(1).atStartOfDay(p.zona()).toInstant();
            while (i < eventos.size() && eventos.get(i).em().isBefore(fimDoDia)) {
                Evento e = eventos.get(i++);
                lote = lote.add(e.lote());
                vend = vend.add(e.vendidos());
                fora = fora.add(e.fora());
            }
            out.add(new TesteSerieDia(dia, lote.subtract(vend).subtract(fora).max(BigDecimal.ZERO), vend));
            dia = dia.plusDays(1);
        }
        return out;
    }

    /**
     * Mediana por unidade: com total inteiro, a média das duas unidades do meio (ou a do meio); com fração, o
     * primeiro tempo em que o acumulado passa da metade.
     */
    private static BigDecimal mediana(List<Peca> porTempo, BigDecimal total) {
        BigDecimal semZeros = total.stripTrailingZeros();
        if (semZeros.scale() <= 0) {
            long n = total.longValueExact();
            long k1 = (n - 1) / 2;
            long k2 = n / 2;
            return valorNaPosicao(porTempo, k1).add(valorNaPosicao(porTempo, k2)).divide(DOIS, MC);
        }
        BigDecimal metade = total.divide(DOIS, MC);
        BigDecimal acum = BigDecimal.ZERO;
        for (Peca x : porTempo) {
            acum = acum.add(x.qtd);
            if (acum.compareTo(metade) >= 0) {
                return x.dias();
            }
        }
        return porTempo.get(porTempo.size() - 1).dias();
    }

    /** Tempo da unidade na posição {@code k} (a partir de 0) com as peças em ordem de tempo. */
    private static BigDecimal valorNaPosicao(List<Peca> porTempo, long k) {
        BigDecimal posicao = BigDecimal.valueOf(k);
        BigDecimal acum = BigDecimal.ZERO;
        for (Peca x : porTempo) {
            acum = acum.add(x.qtd);
            if (acum.compareTo(posicao) > 0) {
                return x.dias();
            }
        }
        return porTempo.get(porTempo.size() - 1).dias();
    }

    private static void inserirOrdenado(List<Unidade> fila, Unidade u) {
        int i = fila.size();
        while (i > 0 && fila.get(i - 1).entrada.isAfter(u.entrada)) {
            i--;
        }
        fila.add(i, u);
    }

    private static BigDecimal percentual(BigDecimal parte, BigDecimal todo) {
        return todo.signum() > 0 ? parte.divide(todo, MC).multiply(CEM, MC) : BigDecimal.ZERO;
    }

    private static BigDecimal soma(List<BigDecimal> valores) {
        return valores.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
