package com.cernecommerce.adapter.in.converter;

import com.cernecommerce.core.domain.model.estoque.StockCountStatus;
import com.cernecommerce.core.domain.model.estoque.contagem.DecisaoContagem;
import com.cernecommerce.core.domain.model.estoque.contagem.MotivoDiferenca;
import com.cernecommerce.core.domain.model.loja.DiaComercial;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.format.DateTimeFormatter;

/** Textos em português comuns ao CSV e ao PDF da contagem. Nulo vira vazio. */
final class ContagemTexto {

    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")
            .withZone(DiaComercial.ZONA_LOJA);

    private ContagemTexto() {
    }

    static String data(Instant i) {
        return i == null ? "" : DATA.format(i);
    }

    /** "12", "-3", "1,5": sem zeros à direita e com vírgula decimal. */
    static String quantidade(Number n) {
        if (n == null) {
            return "";
        }
        BigDecimal v = new BigDecimal(n.toString()).stripTrailingZeros();
        return v.setScale(Math.max(0, v.scale())).toPlainString().replace('.', ',');
    }

    /** "-184,30": duas casas, sem símbolo nem separador de milhar. */
    static String reais(BigDecimal v) {
        return v == null ? "" : v.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString().replace('.', ',');
    }

    static String decisao(DecisaoContagem d) {
        if (d == null) {
            return "";
        }
        return switch (d) {
            case APROVADO -> "Aprovado";
            case IGNORADO -> "Ignorado";
            case RECONTAGEM -> "Recontagem";
        };
    }

    static String motivo(MotivoDiferenca m) {
        if (m == null) {
            return "";
        }
        return switch (m) {
            case SUMICO -> "Sumiço";
            case QUEBRA -> "Quebra";
            case VENDA_NAO_REGISTRADA -> "Venda não registrada";
            case ERRO_ENTRADA -> "Erro de entrada";
            case CONSUMO_INTERNO -> "Consumo interno";
            case ERRO_CONTAGEM -> "Erro de contagem";
            case OUTRO -> "Outro";
        };
    }

    static String status(StockCountStatus s) {
        return switch (s) {
            case ABERTA -> "Aberta";
            case EM_REVISAO -> "Em revisão";
            case APROVADA, FECHADA -> "Aprovada";
            case PARCIAL -> "Parcial";
            case CANCELADA -> "Cancelada";
        };
    }
}
