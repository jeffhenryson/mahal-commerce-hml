package com.cernecommerce.adapter.out.persistence.repository;

import com.cernecommerce.core.domain.model.crm.LimitesOportunidade;
import com.cernecommerce.core.domain.model.crm.Oportunidade;
import com.cernecommerce.core.domain.model.crm.Oportunidade.Aniversario;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.stream.Collectors;

/**
 * A regra, o valor e a ordem de cada oportunidade, sobre a CTE {@code m} de {@link ClienteListaJdbc}. A lista e os
 * cartões usam daqui, e é isso que faz a quantidade do cartão bater com o total da lista.
 */
final class OportunidadeSql {

    static final String SEM_VALOR = "CAST(NULL AS NUMERIC(14, 2))";

    private static final ZoneId ZONA_LOJA = ZoneId.of("America/Sao_Paulo");
    private static final String PASSOU_DO_DOBRO = "(m.dias_sem > m.intervalo * :opFatorIntervalo"
            + " AND m.dias_sem >= :opResgatarDias)";

    private OportunidadeSql() {
    }

    /** Os parâmetros de todas as condições; os que a consulta não usa são ignorados. */
    static void parametros(MapSqlParameterSource params, LimitesOportunidade l, LocalDate hoje, Instant agora) {
        params.addValue("opContatadoDesde", Timestamp.from(agora.minus(Duration.ofDays(l.contatadoDias()))));
        params.addValue("opTopoPercent", l.maioresCompradoresPercent())
                .addValue("opPrimeiraValor", l.primeiraCompraValorMin())
                .addValue("opPrimeiraFator", l.primeiraCompraFatorTicket())
                .addValue("opPrimeiraDias", l.primeiraCompraDias())
                .addValue("opFatorIntervalo", l.resgatarFatorIntervalo())
                .addValue("opResgatarDias", l.resgatarDiasMin())
                .addValue("opQuasePercent", l.quaseVipPercent())
                .addValue("opCashbackMin", l.cashbackParadoMin())
                .addValue("opCashbackMovDesde", inicio(hoje.minusDays(l.cashbackParadoDias())))
                .addValue("opCashbackExpiraAte", java.sql.Date.valueOf(hoje.plusDays(l.cashbackExpiraDias())))
                .addValue("opCadastroAntes", inicio(hoje.minusDays(l.nuncaCompraramDias())));
    }

    static String condicao(Oportunidade tipo, Aniversario aniversario, LocalDate hoje) {
        return switch (tipo) {
            case ANIVERSARIANTES -> aniversario == Aniversario.MES
                    ? "m.aniversario BETWEEN " + hoje.getMonthValue() * 100 + " AND " + (hoje.getMonthValue() * 100 + 31)
                    : "m.aniversario IN (" + ClienteListaJdbc.aniversarios(hoje,
                            aniversario == Aniversario.HOJE ? 0 : 7).stream().map(String::valueOf)
                            .collect(Collectors.joining(",")) + ")";
            case PRIMEIRA_COMPRA -> "m.op_pedidos = 1 AND m.dias_sem <= :opPrimeiraDias"
                    + " AND (m.op_gasto >= :opPrimeiraValor"
                    + " OR (m.ticket_loja > 0 AND m.op_gasto >= m.ticket_loja * :opPrimeiraFator))";
            case RESGATAR -> "m.op_pedidos >= 3 AND " + PASSOU_DO_DOBRO;
            case ATRASADOS -> "m.op_pedidos >= 3 AND m.dias_sem > m.intervalo AND NOT " + PASSOU_DO_DOBRO;
            case MAIORES_COMPRADORES -> "m.gasto_90d > 0 AND m.gasto_90d >= m.corte_topo";
            case QUASE_VIP -> "m.gasto_90d > 0 AND m.falta_topo * 100 <= m.corte_topo * :opQuasePercent";
            // Saldo sem nenhum ganho nem resgate (acerto manual) também está parado.
            case CASHBACK_PARADO -> "m.cashback > 0 AND m.cashback >= :opCashbackMin AND (m.cashback_mov IS NULL"
                    + " OR m.cashback_mov < :opCashbackMovDesde OR m.expira_em <= :opCashbackExpiraAte)";
            case FIADO_VENCIDO -> "m.vencido > 0";
            case NUNCA_COMPRARAM -> "m.op_pedidos = 0 AND m.cadastrado_em < :opCadastroAntes";
        };
    }

    static String valor(Oportunidade tipo) {
        return switch (tipo) {
            case ANIVERSARIANTES, NUNCA_COMPRARAM -> SEM_VALOR;
            case PRIMEIRA_COMPRA -> "m.op_gasto";
            case RESGATAR, ATRASADOS -> "m.gasto_medio";
            case MAIORES_COMPRADORES -> "m.gasto_90d";
            case QUASE_VIP -> "m.falta_topo";
            case CASHBACK_PARADO -> "m.cashback";
            case FIADO_VENCIDO -> "m.vencido";
        };
    }

    /** Quem foi contatado há pouco vai para o fim, na mesma ordem. */
    static String ordem(Oportunidade tipo, Aniversario aniversario, LocalDate hoje) {
        String expr = switch (tipo) {
            // Na virada do ano, janeiro vem depois de dezembro.
            case ANIVERSARIANTES -> aniversario == Aniversario.SETE_DIAS ? "CASE WHEN m.aniversario < "
                    + (hoje.getMonthValue() * 100 + hoje.getDayOfMonth())
                    + " THEN m.aniversario + 1200 ELSE m.aniversario END ASC" : "m.aniversario ASC";
            case PRIMEIRA_COMPRA -> "m.ultima DESC";
            case RESGATAR, ATRASADOS -> "m.gasto_medio DESC";
            case MAIORES_COMPRADORES -> "m.gasto_90d DESC";
            case QUASE_VIP -> "m.falta_topo ASC";
            case CASHBACK_PARADO -> "m.expira_em ASC";
            case FIADO_VENCIDO -> "m.vencido_desde ASC";
            case NUNCA_COMPRARAM -> "m.cadastrado_em DESC";
        };
        return "m.contatado, " + expr + " NULLS LAST, m.id";
    }

    private static Timestamp inicio(LocalDate dia) {
        Instant instante = dia.atStartOfDay(ZONA_LOJA).toInstant();
        return Timestamp.from(instante);
    }
}
