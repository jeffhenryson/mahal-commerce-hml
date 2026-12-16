package com.cernecommerce.core.ports.out.crm;

import com.cernecommerce.core.domain.model.crm.CashbackPorPedido;
import com.cernecommerce.core.domain.model.crm.EventoTimeline;
import com.cernecommerce.core.domain.model.crm.PadraoDeCompra;
import com.cernecommerce.core.domain.model.crm.TimelineCursor;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/**
 * O que a ficha do cliente lê além dos números da lista ({@link ClienteListaQuery}): pedidos e itens para o
 * padrão de compra, alguns contadores e a linha do tempo (PROMPT_BACKEND_CRM_FICHAS, fatia B). Pedido pago e
 * líquido seguem a mesma regra da lista.
 */
public interface FichaClienteQuery {

    /** Pedidos pagos do cliente. */
    List<PadraoDeCompra.Pedido> pedidos(Long customerId);

    /** Um por SKU comprado em pedido pago, sem a parte devolvida; o SKU devolvido inteiro não vem. */
    List<PadraoDeCompra.Item> itens(Long customerId);

    Extras extras(Long customerId, Instant agora);

    /**
     * Eventos dos tipos pedidos, do mais recente ao mais antigo, depois de {@code depois} (nulo = do começo).
     *
     * @param tipos  não vazio
     * @param limite quantos no máximo
     */
    List<EventoTimeline.Linha> timeline(Long customerId, Set<EventoTimeline.Tipo> tipos, TimelineCursor depois,
            int limite);

    /**
     * Fatia C — os lançamentos de cashback do cliente, com o item e o número do pedido, em ordem de id.
     *
     * @param desde só os lançados a partir deste instante; nulo = todos
     */
    List<CashbackPorPedido.Lancamento> cashback(Long customerId, Instant desde);

    /**
     * @param vencidoDesde     vencimento mais antigo entre os marcados vencidos em aberto; nulo sem vencido
     * @param cashbackPendente ganho ainda na carência
     * @param marcadosAbertos  marcados em aberto (aberto, parcial ou vencido)
     */
    record Extras(LocalDate vencidoDesde, BigDecimal cashbackPendente, long marcadosAbertos, long notas) {
    }
}
