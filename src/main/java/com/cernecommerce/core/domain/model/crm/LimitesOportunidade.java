package com.cernecommerce.core.domain.model.crm;

import java.math.BigDecimal;

/** Os limites das regras de oportunidade (PROMPT_BACKEND_CRM_OPORTUNIDADES, E1). */
public record LimitesOportunidade(BigDecimal primeiraCompraValorMin, BigDecimal primeiraCompraFatorTicket,
        int primeiraCompraDias, BigDecimal resgatarFatorIntervalo, int resgatarDiasMin,
        int maioresCompradoresPercent, int quaseVipPercent, BigDecimal cashbackParadoMin, int cashbackParadoDias,
        int cashbackExpiraDias, int nuncaCompraramDias, int contatadoDias, int retornoDias) {

    public static final LimitesOportunidade PADRAO = new LimitesOportunidade(new BigDecimal("80.00"),
            new BigDecimal("1.5"), 30, new BigDecimal("2.0"), 15, 10, 15, new BigDecimal("5.00"), 30, 7, 7, 14, 14);
}
