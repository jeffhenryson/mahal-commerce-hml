package com.cernecommerce.core.ports.in;

import com.cernecommerce.core.domain.model.crm.PainelOportunidades;

/** Página de oportunidades do CRM (PROMPT_BACKEND_CRM_OPORTUNIDADES, fatia B). */
public interface OportunidadeUseCase {

    /** Guardado por até 60 s. Sem a permissão do fiado ou do cashback, o cartão correspondente não vem. */
    PainelOportunidades painel(boolean verFiado, boolean verCashback);

    /** Depois de mudar a configuração: o próximo {@link #painel} é calculado de novo. */
    void esquecer();
}
