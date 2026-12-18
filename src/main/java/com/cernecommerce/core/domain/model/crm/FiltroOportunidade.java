package com.cernecommerce.core.domain.model.crm;

import com.cernecommerce.core.domain.exception.crm.InvalidCustomerFilterException;

/**
 * {@code ?oportunidade=} na base de clientes. Fica fora de {@link CriteriosCliente} porque não entra em segmento salvo.
 *
 * @param aniversario só em {@code aniversariantes}; nulo nas outras
 * @param ordemDela   sem {@code sort} no pedido, vale a ordem da oportunidade
 */
public record FiltroOportunidade(Oportunidade tipo, Oportunidade.Aniversario aniversario, boolean ordemDela) {

    public FiltroOportunidade {
        if (tipo == Oportunidade.ANIVERSARIANTES && aniversario == null) {
            aniversario = Oportunidade.Aniversario.MES;
        }
    }

    /** @return nulo sem {@code oportunidade} */
    public static FiltroOportunidade de(String oportunidade, String aniversario, String sort) {
        Oportunidade tipo = Oportunidade.de(oportunidade);
        boolean comAniversario = aniversario != null && !aniversario.isBlank();
        if (comAniversario && tipo != Oportunidade.ANIVERSARIANTES) {
            throw new InvalidCustomerFilterException("aniversario", "só vale com oportunidade=aniversariantes");
        }
        return tipo == null ? null : new FiltroOportunidade(tipo,
                comAniversario ? Oportunidade.Aniversario.de(aniversario) : null, sort == null || sort.isBlank());
    }

    FiltroOportunidade comOrdemDela() {
        return new FiltroOportunidade(tipo, aniversario, true);
    }
}
