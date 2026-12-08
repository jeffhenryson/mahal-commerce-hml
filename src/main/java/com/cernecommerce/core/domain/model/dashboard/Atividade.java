package com.cernecommerce.core.domain.model.dashboard;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * "Atividade recente" do dashboard: o que aconteceu na loja, em frases ("Venda de R$ 52,57 no balcão",
 * "Cashback de R$ 1,58 para Jefferson", "Estoque baixo: Piteira Murano"). Nunca o nome do evento
 * ({@code PDV_SALE_COMPLETED}) nem código de produto. Eventos de sistema não entram: só os desta lista.
 */
public final class Atividade {

    private Atividade() {
    }

    /** Ações de auditoria que viram frase. O resto (login, permissão, configuração…) fica de fora. */
    public static final Set<String> ACOES_DO_FEED = Set.of("CASHBACK_EARNED", "CASHBACK_REDEEMED",
            "RECEIVABLE_CREATED", "RECEIVABLE_PAID", "STOCK_BELOW_REORDER_POINT", "ORDER_CANCELLED",
            "ORDER_REFUNDED", "SALES_GOAL_UPDATED", "SALES_GOAL_DELETED", "CUSTOMER_CREDIT_LIMIT_CHANGED",
            "PRODUCT_TEST_FLAG_CHANGED");

    /** Vendas do mesmo canal (ou alertas de estoque) a menos disto uma da outra viram um item só. */
    public static final Duration JANELA_AGRUPAMENTO = Duration.ofMinutes(5);

    /** {@code OUTRO}: ação do feed ainda sem frase própria — texto genérico, nunca o código do evento. */
    public enum Tipo { VENDA, CASHBACK_GANHO, CASHBACK_USADO, MARCADO_CRIADO, MARCADO_RECEBIDO, ESTOQUE_BAIXO,
        PEDIDO_CANCELADO, REEMBOLSO, META_ALTERADA, LIMITE_CREDITO, PRODUTO_TESTE, OUTRO }

    /**
     * Um item do feed.
     *
     * @param icone     nome do Material Icon
     * @param link      rota do admin onde se age sobre o item
     * @param agrupados quantos acontecimentos o item junta (1 = sozinho)
     */
    public record Item(Tipo tipo, String icone, String frase, BigDecimal valor, Instant quando, String link,
            int agrupados) {
    }

    /** Venda paga, crua. {@code canal}: BALCAO, MESA ou MARKETPLACE. */
    public record Venda(Long orderId, BigDecimal valor, String canal, String cliente, Instant quando) {
    }

    /**
     * Evento de auditoria já resolvido: {@code valor}, {@code cliente} e {@code produto} vêm dos detalhes
     * do evento (nome do cliente e do produto já trocados pelo id/sku).
     */
    public record Evento(String acao, Instant quando, BigDecimal valor, String cliente, String produto,
            Long orderId, java.util.Map<String, String> detalhes) {

        public Evento {
            detalhes = detalhes == null ? java.util.Map.of() : java.util.Map.copyOf(detalhes);
        }

        public Evento(String acao, Instant quando, BigDecimal valor, String cliente, String produto, Long orderId) {
            this(acao, quando, valor, cliente, produto, orderId, null);
        }

        /** Campo cru dos detalhes do evento (texto), ou nulo. */
        public String detalhe(String campo) {
            String v = detalhes.get(campo);
            return v == null || v.isBlank() || "null".equals(v) ? null : v;
        }
    }

    /**
     * Monta o feed: junta vendas e eventos, do mais novo para o mais antigo, agrupa as vendas seguidas do
     * mesmo canal e os alertas de estoque seguidos (até 5 min do mais novo do grupo) e corta em
     * {@code limite}.
     */
    public static List<Item> montar(List<Venda> vendas, List<Evento> eventos, int limite) {
        List<Bruto> brutos = new ArrayList<>();
        for (Venda v : vendas) {
            brutos.add(new Bruto(new Item(Tipo.VENDA, "point_of_sale", fraseVenda(v.valor(), v.canal(), v.cliente()),
                    v.valor(), v.quando(), "/app/vendas/pedidos", 1), "VENDA:" + v.canal(), v.canal(), null));
        }
        for (Evento e : eventos) {
            // Fora da lista (login, permissão…) não entra; dentro dela, ação sem frase vira texto genérico.
            if (!ACOES_DO_FEED.contains(e.acao())) {
                continue;
            }
            Item item = traduzir(e);
            if (item != null) {
                String chave = item.tipo() == Tipo.ESTOQUE_BAIXO ? "ESTOQUE" : null;
                brutos.add(new Bruto(item, chave, null, item.tipo() == Tipo.ESTOQUE_BAIXO ? produtoDe(e) : null));
            }
        }
        brutos.sort((a, b) -> b.item().quando().compareTo(a.item().quando()));

        List<Item> saida = new ArrayList<>();
        Grupo grupo = null;
        for (Bruto b : brutos) {
            if (grupo != null && grupo.aceita(b)) {
                grupo.juntar(b);
                saida.set(saida.size() - 1, grupo.item());
                continue;
            }
            grupo = new Grupo(b);
            saida.add(grupo.item());
        }
        return saida.size() > limite ? List.copyOf(saida.subList(0, limite)) : List.copyOf(saida);
    }

    private record Bruto(Item item, String chave, String canal, String produto) {
    }

    /** Itens seguidos com a mesma chave, a até 5 min do mais novo. */
    private static final class Grupo {
        private final Bruto primeiro;
        private Instant maisAntigo;
        private BigDecimal soma;
        private int n = 1;
        private int produtos = 1;

        Grupo(Bruto primeiro) {
            this.primeiro = primeiro;
            this.maisAntigo = primeiro.item().quando();
            this.soma = primeiro.item().valor();
        }

        boolean aceita(Bruto b) {
            return primeiro.chave() != null && primeiro.chave().equals(b.chave())
                    && Duration.between(b.item().quando(), primeiro.item().quando()).compareTo(JANELA_AGRUPAMENTO) <= 0;
        }

        void juntar(Bruto b) {
            n++;
            maisAntigo = b.item().quando();
            if (b.item().tipo() == Tipo.ESTOQUE_BAIXO) {
                produtos++;
            }
            if (soma != null && b.item().valor() != null) {
                soma = soma.add(b.item().valor());
            }
        }

        Item item() {
            Item base = primeiro.item();
            if (n == 1) {
                return base;
            }
            String frase = base.tipo() == Tipo.VENDA
                    ? n + " vendas " + preposicaoCanal(primeiro.canal()) + " em "
                            + minutos(Duration.between(maisAntigo, base.quando()))
                    : "Estoque baixo: " + (primeiro.produto() == null ? "produtos" : primeiro.produto()) + " e mais "
                            + (produtos - 1);
            return new Item(base.tipo(), base.icone(), frase, soma, base.quando(), base.link(), n);
        }
    }

    private static String produtoDe(Evento e) {
        return e.produto() == null ? "produto sem nome" : e.produto();
    }

    static Item traduzir(Evento e) {
        String cliente = e.cliente() == null || e.cliente().isBlank() ? null : primeiroNome(e.cliente());
        return switch (e.acao()) {
            case "CASHBACK_EARNED" -> new Item(Tipo.CASHBACK_GANHO, "savings",
                    "Cashback de " + brl(e.valor()) + (cliente == null ? "" : " para " + cliente), e.valor(),
                    e.quando(), "/app/crm/cashback", 1);
            case "CASHBACK_REDEEMED" -> new Item(Tipo.CASHBACK_USADO, "redeem",
                    (cliente == null ? "Cliente" : cliente) + " usou " + brl(e.valor()) + " de cashback", e.valor(),
                    e.quando(), "/app/crm/cashback", 1);
            case "RECEIVABLE_CREATED" -> new Item(Tipo.MARCADO_CRIADO, "edit_note",
                    "Marcado de " + brl(e.valor()) + (cliente == null ? "" : " para " + cliente), e.valor(),
                    e.quando(), "/app/vendas/marcados", 1);
            case "RECEIVABLE_PAID" -> new Item(Tipo.MARCADO_RECEBIDO, "task_alt",
                    cliente == null ? "Marcado recebido" : cliente + " pagou o marcado", e.valor(), e.quando(),
                    "/app/vendas/marcados", 1);
            case "STOCK_BELOW_REORDER_POINT" -> new Item(Tipo.ESTOQUE_BAIXO, "inventory_2",
                    "Estoque baixo: " + (e.produto() == null ? "produto sem nome" : e.produto()), null, e.quando(),
                    "/app/estoque/alertas", 1);
            case "ORDER_CANCELLED" -> new Item(Tipo.PEDIDO_CANCELADO, "block", "Pedido cancelado", null, e.quando(),
                    "/app/vendas/pedidos", 1);
            case "ORDER_REFUNDED" -> new Item(Tipo.REEMBOLSO, "undo",
                    e.valor() == null || e.valor().signum() == 0 ? "Reembolso de pedido"
                            : "Reembolso de " + brl(e.valor()),
                    e.valor(), e.quando(), "/app/vendas/pedidos", 1);
            case "SALES_GOAL_UPDATED", "SALES_GOAL_DELETED" -> new Item(Tipo.META_ALTERADA, "flag", fraseMeta(e),
                    e.valor(), e.quando(), "/app/indicadores/vendas", 1);
            case "CUSTOMER_CREDIT_LIMIT_CHANGED" -> new Item(Tipo.LIMITE_CREDITO, "credit_score", fraseLimite(e),
                    decimal(e.detalhe("after")), e.quando(), "/app/vendas/marcados", 1);
            case "PRODUCT_TEST_FLAG_CHANGED" -> new Item(Tipo.PRODUTO_TESTE, "science",
                    (e.produto() == null ? "Produto" : e.produto())
                            + ("true".equals(e.detalhe("testProduct")) ? " marcado como Produto teste — sai dos indicadores"
                                    : " voltou para os indicadores (deixou de ser Produto teste)"),
                    null, e.quando(), "/app/estoque/produtos", 1);
            default -> new Item(Tipo.OUTRO, "info", "Alteração registrada", null, e.quando(), null, 1);
        };
    }

    /** "Meta de dezembro alterada para R$ 5.000" / "definida" / "removida"; mês fechado avisa. */
    static String fraseMeta(Evento e) {
        String mes = nomeDoMes(e.detalhe("month"));
        String sufixo = "true".equals(e.detalhe("closedMonth")) ? " (mês já fechado)" : "";
        if ("SALES_GOAL_DELETED".equals(e.acao())) {
            return "Meta de " + mes + " removida" + sufixo;
        }
        String valor = e.valor() == null ? "" : " " + brlInteiro(e.valor());
        BigDecimal antes = decimal(e.detalhe("previousAmount"));
        if (antes == null) {
            return "Meta de " + mes + " definida em" + valor + sufixo;
        }
        return "Meta de " + mes + " alterada: " + brlInteiro(antes) + " →" + valor + sufixo;
    }

    /** "Limite de crédito de Fernanda Alves: R$ 100 → R$ 200" (canal entre parênteses; nulo = sem limite). */
    static String fraseLimite(Evento e) {
        String canal = switch (e.detalhe("channel") == null ? "TOTAL" : e.detalhe("channel")) {
            case "BALCAO" -> " no balcão";
            case "MESA" -> " na mesa";
            case "MARKETPLACE" -> " no app";
            default -> "";
        };
        String quem = e.cliente() == null || e.cliente().isBlank() ? "cliente" : e.cliente().trim();
        return "Limite de crédito" + canal + " de " + quem + ": " + limite(decimal(e.detalhe("before"))) + " → "
                + limite(decimal(e.detalhe("after")));
    }

    private static String limite(BigDecimal v) {
        return v == null ? "sem limite" : brlInteiro(v);
    }

    /** "2026-12" → "dezembro"; formato inesperado volta como veio ("o mês" se nulo). */
    static String nomeDoMes(String anoMes) {
        if (anoMes == null) return "o mês";
        try {
            return java.time.YearMonth.parse(anoMes).getMonth()
                    .getDisplayName(java.time.format.TextStyle.FULL, Locale.forLanguageTag("pt-BR"));
        } catch (java.time.format.DateTimeParseException ex) {
            return anoMes;
        }
    }

    private static BigDecimal decimal(String v) {
        if (v == null) return null;
        try {
            return new BigDecimal(v);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    /** {@link #brl} sem ",00" quando o valor é inteiro: "R$ 5.000", "R$ 99,90". */
    public static String brlInteiro(BigDecimal valor) {
        String s = brl(valor);
        return s.endsWith(",00") ? s.substring(0, s.length() - 3) : s;
    }

    static String fraseVenda(BigDecimal valor, String canal, String cliente) {
        String base = "Venda de " + brl(valor) + " " + preposicaoCanal(canal);
        return cliente == null || cliente.isBlank() ? base : base + " · " + primeiroNome(cliente);
    }

    static String preposicaoCanal(String canal) {
        if (canal == null) return "na loja";
        return switch (canal) {
            case "BALCAO" -> "no balcão";
            case "MESA" -> "na mesa";
            case "MARKETPLACE" -> "no app";
            default -> "na loja";
        };
    }

    static String minutos(Duration d) {
        long m = Math.max(1, (d.toSeconds() + 59) / 60);
        return m + " min";
    }

    static String primeiroNome(String nome) {
        String n = nome.trim();
        int espaco = n.indexOf(' ');
        return espaco > 0 ? n.substring(0, espaco) : n;
    }

    /** "R$ 52,57" (espaço comum, não o NBSP do {@link NumberFormat}). */
    public static String brl(BigDecimal valor) {
        BigDecimal v = valor == null ? BigDecimal.ZERO : valor;
        return NumberFormat.getCurrencyInstance(Locale.forLanguageTag("pt-BR")).format(v).replace(' ', ' ');
    }
}
