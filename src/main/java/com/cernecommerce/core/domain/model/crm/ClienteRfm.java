package com.cernecommerce.core.domain.model.crm;

import java.time.LocalDate;

/**
 * O RFM como a lista e a ficha devolvem.
 *
 * @param r     nulo, como {@code f} e {@code m}, em SEM_COMPRAS e PERDIDOS
 * @param desde dia em que entrou no segmento; nulo em quem acabou de ser cadastrado
 */
public record ClienteRfm(Integer r, Integer f, Integer m, SegmentoRfm segmento, LocalDate desde) {

    public static final ClienteRfm SEM_COMPRAS = new ClienteRfm(null, null, null, SegmentoRfm.SEM_COMPRAS, null);
}
