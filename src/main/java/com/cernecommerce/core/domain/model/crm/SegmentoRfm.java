package com.cernecommerce.core.domain.model.crm;

/**
 * Segmento RFM do cliente (PROMPT_BACKEND_CRM_OPORTUNIDADES, A2), na ordem em que as regras são testadas. Não é o
 * {@code segmento} do cadastro (Novo, Recorrente, VIP...), que continua existindo ao lado.
 */
public enum SegmentoRfm {
    SEM_COMPRAS,
    PERDIDOS,
    NOVOS,
    CAMPEOES,
    FIEIS,
    PROMISSORES,
    PRECISAM_ATENCAO,
    EM_RISCO,
    HIBERNANDO;

    /** As regras 4 a 9: toda combinação de notas cai em exatamente um. */
    public static SegmentoRfm dasNotas(int r, int f) {
        if (r >= 4 && f >= 4) {
            return CAMPEOES;
        }
        if (r >= 3 && f >= 3) {
            return FIEIS;
        }
        if (r >= 4) {
            return PROMISSORES;
        }
        if (r == 3) {
            return PRECISAM_ATENCAO;
        }
        return f >= 3 ? EM_RISCO : HIBERNANDO;
    }
}
