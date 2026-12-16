package com.cernecommerce.core.domain.model.crm;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Cashback de um mês da loja para o gráfico da ficha (PROMPT_BACKEND_CRM_FICHAS, fatia C). Valores positivos.
 *
 * @param mes      {@code yyyy-MM}, no fuso da loja
 * @param ganho    soma dos EARNED lançados no mês, mesmo os depois estornados
 * @param usado    resgatado no mês menos o resgate devolvido no mês (pedido cancelado)
 * @param expirado vencido no mês, só a sobra que não foi resgatada
 */
public record CashbackPorMes(String mes, BigDecimal ganho, BigDecimal usado, BigDecimal expirado) {

    public static final int MESES_PADRAO = 12;
    public static final int MESES_MAX = 36;

    /** O primeiro dia do mês mais antigo da janela de {@code meses} que termina no mês de {@code hoje}. */
    public static LocalDate inicio(LocalDate hoje, int meses) {
        return YearMonth.from(hoje).minusMonths(meses - 1L).atDay(1);
    }

    /**
     * Sempre {@code meses} linhas, da mais antiga à do mês atual, com zero no mês sem movimento. O estorno de um
     * ganho (REVERSED) não entra: ele desfaz o ganho, não é uso nem vencimento.
     */
    public static List<CashbackPorMes> agrupar(List<CashbackPorPedido.Lancamento> lancamentos, LocalDate hoje,
            int meses) {
        Map<YearMonth, BigDecimal[]> porMes = new LinkedHashMap<>();
        YearMonth primeiro = YearMonth.from(inicio(hoje, meses));
        for (int i = 0; i < meses; i++) {
            porMes.put(primeiro.plusMonths(i),
                    new BigDecimal[] {BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO});
        }
        for (CashbackPorPedido.Lancamento l : lancamentos) {
            BigDecimal[] soma = porMes.get(YearMonth.from(l.criadoEm().atZone(PadraoDeCompra.ZONA_LOJA)));
            if (soma == null) {
                continue;
            }
            switch (l.tipo()) {
                case "EARNED" -> soma[0] = soma[0].add(l.valor());
                case "REDEEMED", "REDEMPTION_REVERSED" -> soma[1] = soma[1].subtract(l.valor());
                case "EXPIRED" -> soma[2] = soma[2].subtract(l.valor());
                default -> {
                    // REVERSED fica fora do gráfico
                }
            }
        }
        List<CashbackPorMes> linhas = new ArrayList<>();
        porMes.forEach((mes, s) -> linhas.add(new CashbackPorMes(mes.toString(), s[0], s[1], s[2])));
        return linhas;
    }
}
