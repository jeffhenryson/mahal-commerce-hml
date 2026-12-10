package com.cernecommerce.core.domain.model.estoque.caixa;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Consumo das caixas numa SAIDA (PROMPT_BACKEND_CAIXAS_CONTAGEM §1.4). Pura: recebe o saldo de antes da saída e
 * as caixas, devolve as que mudaram.
 *
 * <p>Ordem: (1) as soltas; (2) a caixa {@code ABERTA} mais antiga ({@code openedAt}); (3) abre a {@code FECHADA}
 * mais antiga ({@code receivedAt}). Uma saída atravessa quantas caixas precisar. Da caixa sai unidade inteira: a
 * saída de 0,5 sem soltas tira 1 da caixa e o meio que sobra vira solto — é o que acontece na prateleira.</p>
 *
 * <p>Quem garante que o saldo cobre a saída é {@code stock_balance}, já validado antes. Se as caixas não cobrirem
 * (descompasso entre o saldo e as caixas, por drift), consome o que existe e não lança erro, como o FEFO dos
 * lotes.</p>
 */
public final class ConsumoCaixas {

    static final Comparator<StockBox> ABERTA_MAIS_ANTIGA = Comparator
            .comparing(StockBox::openedAt, Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(StockBox::id, Comparator.nullsLast(Comparator.naturalOrder()));

    static final Comparator<StockBox> FECHADA_MAIS_ANTIGA = Comparator
            .comparing(StockBox::receivedAt, Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(StockBox::id, Comparator.nullsLast(Comparator.naturalOrder()));

    private ConsumoCaixas() {
    }

    /** Quem abre a caixa fechada que a saída precisar. */
    public record Abertura(BoxOpenReason motivo, String por, Long pedidoId, Long movimentoId, Instant em) {
    }

    /**
     * @param alteradas    as caixas que mudaram, na ordem em que foram consumidas
     * @param abertasAgora as que estavam fechadas e esta saída abriu (para o aviso do PDV e a auditoria)
     */
    public record Resultado(List<StockBox> alteradas, List<StockBox> abertasAgora) {
    }

    /** {@code saldo − Σ restantes das abertas − Σ unidades das fechadas}; pode dar negativo por drift. */
    public static BigDecimal soltas(BigDecimal saldo, List<StockBox> caixas) {
        long emCaixa = 0;
        for (StockBox b : caixas) {
            if (b.status() == StockBoxStatus.ABERTA) {
                emCaixa += b.remainingUnits();
            } else if (b.status() == StockBoxStatus.FECHADA) {
                emCaixa += b.initialUnits();
            }
        }
        return (saldo == null ? BigDecimal.ZERO : saldo).subtract(BigDecimal.valueOf(emCaixa));
    }

    public static Resultado consumir(BigDecimal saldoAntes, BigDecimal saida, List<StockBox> caixas,
            Abertura abertura) {
        BigDecimal soltas = soltas(saldoAntes, caixas).max(BigDecimal.ZERO);
        BigDecimal falta = saida.subtract(soltas);
        List<StockBox> alteradas = new ArrayList<>();
        List<StockBox> abertasAgora = new ArrayList<>();
        if (falta.signum() <= 0) {
            return new Resultado(alteradas, abertasAgora);
        }

        List<StockBox> abertas = caixas.stream().filter(b -> b.status() == StockBoxStatus.ABERTA)
                .sorted(ABERTA_MAIS_ANTIGA).toList();
        List<StockBox> fechadas = caixas.stream().filter(b -> b.status() == StockBoxStatus.FECHADA)
                .sorted(FECHADA_MAIS_ANTIGA).toList();

        for (StockBox b : abertas) {
            if (falta.signum() <= 0) {
                break;
            }
            int tirar = Math.min(b.remainingUnits(), inteiroParaCima(falta));
            alteradas.add(b.consumir(tirar, abertura.em()));
            falta = falta.subtract(BigDecimal.valueOf(tirar));
        }
        for (StockBox b : fechadas) {
            if (falta.signum() <= 0) {
                break;
            }
            StockBox aberta = b.abrir(abertura.motivo(), abertura.por(), abertura.pedidoId(), abertura.movimentoId(),
                    abertura.em());
            abertasAgora.add(aberta);
            int tirar = Math.min(aberta.remainingUnits(), inteiroParaCima(falta));
            alteradas.add(aberta.consumir(tirar, abertura.em()));
            falta = falta.subtract(BigDecimal.valueOf(tirar));
        }
        return new Resultado(alteradas, abertasAgora);
    }

    private static int inteiroParaCima(BigDecimal v) {
        return v.setScale(0, RoundingMode.CEILING).intValueExact();
    }
}
