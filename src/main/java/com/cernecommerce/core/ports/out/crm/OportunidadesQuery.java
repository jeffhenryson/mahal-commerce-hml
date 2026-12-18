package com.cernecommerce.core.ports.out.crm;

import com.cernecommerce.core.domain.model.crm.DadosOportunidade;
import com.cernecommerce.core.domain.model.crm.PainelOportunidades.CartaoOportunidade;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/** Leituras das oportunidades além da lista, que é de {@link ClienteListaQuery}. */
public interface OportunidadesQuery {

    /** Todos os cartões, com as mesmas regras e a mesma ordem da lista. Os filtros da consulta também valem. */
    Cartoes cartoes(ClienteListaQuery.Consulta consulta);

    /** Primeira compra e produto favorito; cliente sem pedido pago não vem. */
    Map<Long, DadosOportunidade.Detalhes> detalhes(Collection<Long> customerIds);

    SemDados semDados();

    record Cartoes(long contadorMenu, List<CartaoOportunidade> cartoes) {
    }

    record SemDados(long semAniversario, long semTelefone) {
    }
}
