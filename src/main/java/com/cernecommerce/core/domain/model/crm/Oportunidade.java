package com.cernecommerce.core.domain.model.crm;

import com.cernecommerce.core.domain.exception.crm.InvalidCustomerFilterException;

import java.util.Arrays;
import java.util.Locale;

/**
 * As nove listas de "quem chamar" (PROMPT_BACKEND_CRM_OPORTUNIDADES, B1), na ordem dos cartões. A regra de cada uma
 * está em {@code OportunidadeSql}, usada pela lista e pelo cartão.
 */
public enum Oportunidade {
    ANIVERSARIANTES,
    PRIMEIRA_COMPRA,
    RESGATAR,
    ATRASADOS,
    MAIORES_COMPRADORES,
    QUASE_VIP,
    CASHBACK_PARADO,
    FIADO_VENCIDO,
    NUNCA_COMPRARAM;

    /** O nome na API: {@code primeira-compra}. */
    public String codigo() {
        return name().toLowerCase(Locale.ROOT).replace('_', '-');
    }

    /** Tem valor em dinheiro; nas outras o cartão vem com {@code valor} nulo. */
    public boolean temValor() {
        return this != ANIVERSARIANTES && this != NUNCA_COMPRARAM;
    }

    /** @return nulo quando o parâmetro não veio */
    public static Oportunidade de(String codigo) {
        if (codigo == null || codigo.isBlank()) {
            return null;
        }
        return Arrays.stream(values()).filter(o -> o.codigo().equals(codigo.trim().toLowerCase(Locale.ROOT)))
                .findFirst().orElseThrow(() -> new InvalidCustomerFilterException("oportunidade", "'" + codigo
                        + "' não é um destes: " + Arrays.stream(values()).map(Oportunidade::codigo).toList()));
    }

    /** O recorte de {@link #ANIVERSARIANTES}. */
    public enum Aniversario {
        HOJE, SETE_DIAS, MES;

        static Aniversario de(String valor) {
            return switch (valor.trim().toUpperCase(Locale.ROOT)) {
                case "HOJE" -> HOJE;
                case "7D" -> SETE_DIAS;
                case "MES" -> MES;
                default -> throw new InvalidCustomerFilterException("aniversario",
                        "'" + valor + "' não é um destes: [HOJE, 7D, MES]");
            };
        }
    }
}
