package com.cernecommerce.core.ports.in;

import com.cernecommerce.core.domain.model.dashboard.Atencao;
import com.cernecommerce.core.domain.model.dashboard.Atividade;

import java.util.List;

/** Dashboard geral do admin. */
public interface DashboardUseCase {

    /** Atividade recente em frases, já agrupada; no máximo {@code limite} itens. */
    List<Atividade.Item> atividade(int limite);

    /**
     * O que precisa de atenção agora. Vazia = tudo em ordem.
     *
     * @param gerenteDeEstoque inclui as contagens aguardando aprovação. Elas mostram a diferença, que quem conta não
     *                         pode ver: sem {@code ESTOQUE_STOCK_MANAGE}, passe {@code false}
     * @param gerenciaAtencao  inclui os clientes "de olho" com a revisão vencida (V231), para quem tem
     *                         {@code CRM_CUSTOMER_ATENCAO_MANAGE}
     */
    List<Atencao.Item> atencao(boolean gerenteDeEstoque, boolean gerenciaAtencao);
}
