package com.cernecommerce.core.domain.model.estoque.caixa;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;

/**
 * Resumo das caixas de um SKU num depósito (ou somado): fechadas, abertas e as soltas, que não são guardadas —
 * {@code soltas = saldo − Σ restantes das abertas − Σ unidades das fechadas}.
 */
public record BoxSummary(int closed, int closedUnits, List<Open> open, BigDecimal loose) {

    public BoxSummary {
        open = open == null ? List.of() : List.copyOf(open);
    }

    public record Open(String code, int remaining, int initial) {
    }

    /** @param ativas caixas do SKU; as que não estão {@code FECHADA}/{@code ABERTA} são ignoradas */
    public static BoxSummary de(BigDecimal saldo, List<StockBox> ativas) {
        int closed = 0;
        int closedUnits = 0;
        for (StockBox b : ativas) {
            if (b.status() == StockBoxStatus.FECHADA) {
                closed++;
                closedUnits += b.initialUnits();
            }
        }
        List<Open> open = ativas.stream().filter(b -> b.status() == StockBoxStatus.ABERTA)
                .sorted(ConsumoCaixas.ABERTA_MAIS_ANTIGA)
                .map(b -> new Open(b.code(), b.remainingUnits(), b.initialUnits()))
                .toList();
        return new BoxSummary(closed, closedUnits, open, ConsumoCaixas.soltas(saldo, ativas));
    }

    /** Soma de resumos (a lista do catálogo sem depósito soma todos). */
    public static BoxSummary somar(List<BoxSummary> partes) {
        int closed = 0;
        int closedUnits = 0;
        BigDecimal loose = BigDecimal.ZERO;
        List<Open> open = new java.util.ArrayList<>();
        for (BoxSummary p : partes) {
            closed += p.closed();
            closedUnits += p.closedUnits();
            loose = loose.add(p.loose());
            open.addAll(p.open());
        }
        open.sort(Comparator.comparing(Open::code, Comparator.nullsLast(Comparator.naturalOrder())));
        return new BoxSummary(closed, closedUnits, open, loose);
    }
}
