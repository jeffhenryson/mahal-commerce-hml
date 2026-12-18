package com.cernecommerce.core.ports.in;

import com.cernecommerce.core.domain.model.crm.MatrizRfm;
import com.cernecommerce.core.domain.model.crm.SegmentoRfm;

import java.util.List;
import java.util.Map;

/** RFM e ritmo de compra dos clientes (PROMPT_BACKEND_CRM_OPORTUNIDADES, fatia A). */
public interface MetricasClienteUseCase {

    /** Refaz cortes, notas, segmentos e o mês corrente do histórico da base inteira. Devolve quantos clientes. */
    int recalcularTodos();

    /** Refaz só este cliente, contra os cortes guardados. Repetir não tem efeito; cliente excluído é ignorado. */
    void recalcular(Long customerId);

    /** Já houve uma rodada completa. */
    boolean temCortes();

    MatrizRfm matriz();

    /** Todos os segmentos, com zeros. */
    Map<SegmentoRfm, Long> contarPorSegmento();

    /** Do mês mais antigo ao atual; mês sem registro não vem. */
    List<MatrizRfm.MesRfm> historico(Long customerId, int meses);
}
