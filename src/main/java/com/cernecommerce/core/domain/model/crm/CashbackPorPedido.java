package com.cernecommerce.core.domain.model.crm;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Uma linha do extrato de cashback agrupado por pedido e tipo (PROMPT_BACKEND_CRM_FICHAS, fatia C). Duas sessões de
 * R$ 0,75 no mesmo pedido viram uma linha de R$ 1,50 com dois itens. Lançamento sem pedido fica em linha própria.
 *
 * @param chave        {@code orderId:TIPO}, ou {@code E{id}:TIPO} sem pedido; estável entre páginas
 * @param em           o lançamento mais antigo do grupo
 * @param total        soma dos lançamentos, com sinal; no EARNED é o ganho original, mesmo já estornado
 * @param disponivelEm a liberação mais cedo do grupo
 * @param expiraEm     o vencimento mais cedo do grupo (só EARNED)
 * @param motivo       o motivo escrito na revogação manual (V232) ou "Presente de aniversário" (V245), se houver
 * @param revogavel    EARNED com algum item ainda não anulado
 */
public record CashbackPorPedido(String chave, String tipo, Long orderId, String orderNumber, Instant em,
        BigDecimal total, Instant disponivelEm, Instant expiraEm, String motivo, boolean revogavel,
        List<ItemCashback> itens) {

    /**
     * @param anulado o ganho tem estorno ou expiração apontando para ele; nos outros tipos, sempre {@code false}
     */
    public record ItemCashback(Long entryId, Long orderItemId, String sku, String nome, BigDecimal quantidade,
            BigDecimal valor, boolean anulado) {
    }

    /** Um lançamento do ledger com o item e o número do pedido, como a consulta devolve. */
    public record Lancamento(Long id, String tipo, Long orderId, String orderNumber, Long orderItemId, String sku,
            String nome, BigDecimal quantidade, BigDecimal valor, Instant criadoEm, Instant disponivelEm,
            Instant expiraEm, String motivo, boolean anulado) {
    }

    /** Agrupa por pedido e tipo, do mais recente ao mais antigo; no empate, pela chave. */
    public static List<CashbackPorPedido> agrupar(List<Lancamento> lancamentos) {
        Map<String, List<Lancamento>> grupos = new LinkedHashMap<>();
        for (Lancamento l : lancamentos) {
            String chave = (l.orderId() == null ? "E" + l.id() : String.valueOf(l.orderId())) + ":" + l.tipo();
            grupos.computeIfAbsent(chave, k -> new ArrayList<>()).add(l);
        }
        List<CashbackPorPedido> linhas = new ArrayList<>();
        grupos.forEach((chave, grupo) -> linhas.add(linha(chave, grupo)));
        linhas.sort(Comparator.comparing(CashbackPorPedido::em).reversed()
                .thenComparing(CashbackPorPedido::chave, Comparator.reverseOrder()));
        return linhas;
    }

    private static CashbackPorPedido linha(String chave, List<Lancamento> grupo) {
        List<Lancamento> ordem = grupo.stream().sorted(Comparator.comparing(Lancamento::id)).toList();
        Lancamento primeiro = ordem.get(0);
        boolean ganho = "EARNED".equals(primeiro.tipo());
        BigDecimal total = BigDecimal.ZERO;
        Instant em = primeiro.criadoEm();
        Instant disponivel = primeiro.disponivelEm();
        Instant expira = null;
        String motivo = null;
        boolean revogavel = false;
        List<ItemCashback> itens = new ArrayList<>();
        for (Lancamento l : ordem) {
            total = total.add(l.valor());
            em = menor(em, l.criadoEm());
            disponivel = menor(disponivel, l.disponivelEm());
            expira = menor(expira, l.expiraEm());
            if (motivo == null) {
                motivo = l.motivo();
            }
            boolean anulado = ganho && l.anulado();
            revogavel |= ganho && !anulado;
            itens.add(new ItemCashback(l.id(), l.orderItemId(), l.sku(), l.nome(),
                    l.quantidade() == null ? null : PadraoDeCompra.quantidade(l.quantidade()), l.valor(), anulado));
        }
        return new CashbackPorPedido(chave, primeiro.tipo(), primeiro.orderId(), primeiro.orderNumber(), em, total,
                disponivel, expira, motivo, revogavel, List.copyOf(itens));
    }

    private static Instant menor(Instant a, Instant b) {
        if (a == null) {
            return b;
        }
        return b == null || a.isBefore(b) ? a : b;
    }
}
