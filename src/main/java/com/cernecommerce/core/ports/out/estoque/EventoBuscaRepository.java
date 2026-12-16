package com.cernecommerce.core.ports.out.estoque;

import com.cernecommerce.core.domain.model.estoque.busca.EventoBusca;
import com.cernecommerce.core.domain.model.estoque.busca.TelaBusca;
import com.cernecommerce.core.domain.model.estoque.busca.TermoSemResultado;

import java.time.Instant;
import java.util.List;

/** Registro de buscas (V236, {@code search_log}). */
public interface EventoBuscaRepository {

    void save(EventoBusca evento);

    /**
     * Os termos do período {@code [de, ate)}, agrupados pelo termo normalizado, os mais vezes primeiro. Sai com
     * {@code temSinonimo} e {@code achaHoje} falsos: quem preenche é o serviço.
     *
     * @param tela nula = todas
     */
    List<TermoSemResultado> agrupar(Instant de, Instant ate, TelaBusca tela, int limite);

    /** Apaga os eventos anteriores ao corte; devolve quantos. */
    long deleteOlderThan(Instant corte);
}
