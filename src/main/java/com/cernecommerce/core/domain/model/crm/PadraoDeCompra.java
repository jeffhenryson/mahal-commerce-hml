package com.cernecommerce.core.domain.model.crm;

import com.cernecommerce.core.domain.model.pedido.OrderSummary.TopProduct;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

/**
 * Como o cliente compra, calculado em Java a partir dos pedidos pagos e dos itens dele (fatia B). Puro: o banco
 * entrega as linhas ({@link Pedido}, {@link Item}) e aqui se agrupa, no fuso da loja.
 */
public final class PadraoDeCompra {

    public static final ZoneId ZONA_LOJA = ZoneId.of("America/Sao_Paulo");

    /** Abaixo disso, dia da semana e faixa horária não dizem nada e saem nulos. */
    public static final int MINIMO_PEDIDOS_PADRAO = 3;

    public static final int MESES = 12;
    public static final int TAMANHO_TOP = 5;
    public static final int HORAS_FAIXA = 3;

    public static final String TIPO_PRODUTO = "PRODUTO";
    public static final String TIPO_SESSAO = "SESSAO";

    /** Um pedido pago, com o líquido da regra do CRM ({@code PedidoPagoSql}). */
    public record Pedido(Instant vendidoEm, String canal, BigDecimal liquido) {
    }

    /**
     * Um SKU que o cliente comprou, somado em todos os pedidos pagos, sem a parte devolvida.
     *
     * @param nomeItem     nome congelado no item (o mais recente)
     * @param nomeCatalogo nome atual do produto ou da variação; nulo para sessão e adicional
     * @param faixa        nome da faixa da sessão ({@code SESS-{id}}); nulo para o resto
     * @param categoriaId  categoria do produto, ou do pai quando é variação
     * @param marcaId      marca do produto, ou do pai quando é variação
     */
    public record Item(String sku, String nomeItem, String nomeCatalogo, String imageUrl, String faixa,
            Long categoriaId, String categoriaNome, Long marcaId, String marcaNome, BigDecimal quantidade,
            BigDecimal total, Instant ultimaCompraEm) {
    }

    private PadraoDeCompra() {
    }

    /** Sempre {@link #MESES} meses, do mais antigo ao atual, com os zerados. */
    public static List<ResumoCliente.Mes> comprasPorMes(List<Pedido> pedidos, LocalDate hoje) {
        YearMonth atual = YearMonth.from(hoje);
        Map<YearMonth, BigDecimal> totais = new LinkedHashMap<>();
        Map<YearMonth, Long> contagem = new LinkedHashMap<>();
        for (int i = MESES - 1; i >= 0; i--) {
            totais.put(atual.minusMonths(i), BigDecimal.ZERO);
            contagem.put(atual.minusMonths(i), 0L);
        }
        for (Pedido p : pedidos) {
            YearMonth mes = YearMonth.from(local(p.vendidoEm()));
            if (totais.containsKey(mes)) {
                totais.merge(mes, valor(p.liquido()), BigDecimal::add);
                contagem.merge(mes, 1L, Long::sum);
            }
        }
        List<ResumoCliente.Mes> out = new ArrayList<>();
        totais.forEach((mes, total) -> out.add(new ResumoCliente.Mes(mes.toString(), dinheiro(total),
                contagem.get(mes))));
        return out;
    }

    /** Por canal, do que tem mais pedidos ao que tem menos; no empate, o de maior total. */
    public static List<ResumoCliente.Canal> canais(List<Pedido> pedidos) {
        Map<String, long[]> contagem = new LinkedHashMap<>();
        Map<String, BigDecimal> totais = new LinkedHashMap<>();
        for (Pedido p : pedidos) {
            if (p.canal() == null) {
                continue;
            }
            contagem.computeIfAbsent(p.canal(), k -> new long[1])[0]++;
            totais.merge(p.canal(), valor(p.liquido()), BigDecimal::add);
        }
        return contagem.entrySet().stream()
                .map(e -> new ResumoCliente.Canal(e.getKey(), e.getValue()[0], dinheiro(totais.get(e.getKey()))))
                .sorted(Comparator.comparingLong(ResumoCliente.Canal::pedidos).reversed()
                        .thenComparing(ResumoCliente.Canal::total, Comparator.reverseOrder())
                        .thenComparing(ResumoCliente.Canal::canal))
                .toList();
    }

    /** O dia com mais pedidos; no empate, o da compra mais recente. */
    public static ResumoCliente.DiaSemana diaSemana(List<Pedido> pedidos) {
        if (pedidos.size() < MINIMO_PEDIDOS_PADRAO) {
            return null;
        }
        long[] contagem = new long[8];
        Instant[] ultima = new Instant[8];
        for (Pedido p : pedidos) {
            int dia = local(p.vendidoEm()).getDayOfWeek().getValue();
            contagem[dia]++;
            if (ultima[dia] == null || p.vendidoEm().isAfter(ultima[dia])) {
                ultima[dia] = p.vendidoEm();
            }
        }
        int melhor = 1;
        for (int dia = 2; dia <= 7; dia++) {
            if (contagem[dia] > contagem[melhor] || (contagem[dia] == contagem[melhor] && contagem[dia] > 0
                    && (ultima[melhor] == null || ultima[dia].isAfter(ultima[melhor])))) {
                melhor = dia;
            }
        }
        return new ResumoCliente.DiaSemana(melhor, contagem[melhor]);
    }

    /**
     * A janela de {@link #HORAS_FAIXA} horas seguidas com mais pedidos. Atravessa a meia-noite (23 a 2), porque o
     * salão funciona até tarde. No empate, a que começa mais cedo no dia.
     */
    public static ResumoCliente.FaixaHoraria faixaHoraria(List<Pedido> pedidos) {
        if (pedidos.size() < MINIMO_PEDIDOS_PADRAO) {
            return null;
        }
        long[] porHora = new long[24];
        for (Pedido p : pedidos) {
            porHora[local(p.vendidoEm()).getHour()]++;
        }
        int melhor = 0;
        long melhorSoma = -1;
        for (int inicio = 0; inicio < 24; inicio++) {
            long soma = 0;
            for (int h = 0; h < HORAS_FAIXA; h++) {
                soma += porHora[(inicio + h) % 24];
            }
            if (soma > melhorSoma) {
                melhor = inicio;
                melhorSoma = soma;
            }
        }
        return new ResumoCliente.FaixaHoraria(melhor, (melhor + HORAS_FAIXA) % 24, melhorSoma);
    }

    /** Os SKUs de maior total; no empate, o de maior quantidade. */
    public static List<ResumoCliente.TopProduto> topProdutos(List<Item> itens) {
        return itens.stream()
                .map(i -> new ResumoCliente.TopProduto(i.sku(), nome(i), i.imageUrl(), tipo(i.sku()),
                        quantidade(i.quantidade()), dinheiro(valor(i.total())), i.ultimaCompraEm()))
                .sorted(Comparator.comparing(ResumoCliente.TopProduto::total, Comparator.reverseOrder())
                        .thenComparing(ResumoCliente.TopProduto::quantidade, Comparator.reverseOrder())
                        .thenComparing(ResumoCliente.TopProduto::sku))
                .limit(TAMANHO_TOP)
                .toList();
    }

    public static List<ResumoCliente.TopGrupo> topCategorias(List<Item> itens) {
        return top(itens, Item::categoriaId, Item::categoriaNome);
    }

    public static List<ResumoCliente.TopGrupo> topMarcas(List<Item> itens) {
        return top(itens, Item::marcaId, Item::marcaNome);
    }

    private static List<ResumoCliente.TopGrupo> top(List<Item> itens, Function<Item, Long> id,
            Function<Item, String> nome) {
        Map<Long, String> nomes = new LinkedHashMap<>();
        Map<Long, BigDecimal> quantidades = new LinkedHashMap<>();
        Map<Long, BigDecimal> totais = new LinkedHashMap<>();
        for (Item i : itens) {
            Long chave = id.apply(i);
            if (chave == null) {
                continue;
            }
            nomes.putIfAbsent(chave, nome.apply(i));
            quantidades.merge(chave, valor(i.quantidade()), BigDecimal::add);
            totais.merge(chave, valor(i.total()), BigDecimal::add);
        }
        return nomes.entrySet().stream()
                .map(e -> new ResumoCliente.TopGrupo(e.getKey(), e.getValue(),
                        quantidade(quantidades.get(e.getKey())), dinheiro(totais.get(e.getKey()))))
                .sorted(Comparator.comparing(ResumoCliente.TopGrupo::total, Comparator.reverseOrder())
                        .thenComparing(ResumoCliente.TopGrupo::quantidade, Comparator.reverseOrder())
                        .thenComparing(ResumoCliente.TopGrupo::id))
                .limit(TAMANHO_TOP)
                .toList();
    }

    /** Sessão e adicional de sessão contam como {@code SESSAO}. */
    static String tipo(String sku) {
        return TopProduct.Kind.of(sku) == TopProduct.Kind.PRODUTO ? TIPO_PRODUTO : TIPO_SESSAO;
    }

    /** O nome dos rankings; a sessão leva a faixa do cadastro e nunca o SKU. */
    static String nome(Item i) {
        String nome = TopProduct.nomeLegivel(i.sku(), i.nomeCatalogo(), i.nomeItem());
        if (TopProduct.NOME_SESSAO.equals(nome) && i.faixa() != null && !i.faixa().isBlank()) {
            return TopProduct.NOME_SESSAO + " · " + i.faixa().trim();
        }
        return nome;
    }

    private static ZonedDateTime local(Instant instante) {
        return instante.atZone(ZONA_LOJA);
    }

    private static BigDecimal valor(BigDecimal v) {
        return Objects.requireNonNullElse(v, BigDecimal.ZERO);
    }

    private static BigDecimal dinheiro(BigDecimal v) {
        return valor(v).setScale(2, RoundingMode.HALF_UP);
    }

    /** 7 em vez de 7.000, sem virar notação científica (10 continua 10). */
    static BigDecimal quantidade(BigDecimal q) {
        BigDecimal limpo = valor(q).stripTrailingZeros();
        return limpo.scale() < 0 ? limpo.setScale(0) : limpo;
    }
}
