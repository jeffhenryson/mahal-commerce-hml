package com.cernecommerce.core.ports.in;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * PDV-F064 — a essência que o cliente comprou numa compra anterior e traz para a sessão de mesa: a lista
 * dos pacotes dele e o uso de cada sessão {@code ESSENCIA_CLIENTE}. O lançamento e o estorno do uso moram
 * no {@code ComandaService}, na mesma transação da sessão.
 */
public interface EssenciaClienteUseCase {

    /**
     * As essências de sessão que o cliente comprou: itens de pedidos {@code CONCLUIDO}, sem os totalmente
     * reembolsados e, com validade configurada, sem os vencidos. Das mais recentes para as mais antigas.
     */
    List<EssenciaComprada> listarCompradas(Long customerId);

    /**
     * "Buscar pela compra": o pedido pelo número (o do cupom, com ou sem {@code #}). Pedido com cliente traz o
     * cliente e todas as essências dele ({@link #listarCompradas}); pedido anônimo traz só as essências daquele
     * pedido, que valem em qualquer mesa. Pedido não concluído (reembolsado, cancelado…) vem com a lista vazia.
     *
     * @throws com.cernecommerce.core.domain.exception.pedido.OrderNotFoundException número inexistente
     */
    CompraEssencias buscarPelaCompra(String numero);

    /**
     * O uso de cada linha de sessão {@code ESSENCIA_CLIENTE}, por id da linha. Linha sem uso fica de fora.
     */
    Map<Long, UsoDaSessao> usosDasSessoes(Collection<Long> comandaItemIds);

    /**
     * @param quantidade unidades que continuam do cliente: compradas menos reembolsadas
     * @param limiteUsos {@code sessions_per_unit} × {@code quantidade}; nulo sem "rende"
     * @param usos       usos não estornados
     * @param ultimoUso  o uso não estornado mais recente
     */
    record EssenciaComprada(Long orderId, String orderNumber, Long orderItemId, String sku, String sabor,
            String marca, String peso, Long tierId, Instant compradaEm, int quantidade, long usos,
            Long limiteUsos, Instant ultimoUso) {
    }

    /**
     * @param customerId   dono do pedido; nulo na compra anônima
     * @param customerName nome do dono; nulo na compra anônima
     * @param essencias    do cliente, ou só do pedido quando ele é anônimo
     */
    record CompraEssencias(Long orderId, String orderNumber, String status, Long customerId, String customerName,
            List<EssenciaComprada> essencias) {
    }

    /**
     * @param pedidoItemId o item do pedido de onde veio a essência
     * @param ordem        número deste uso no pacote (1, 2, …), contando os não estornados até ele; nulo se
     *                     este uso foi estornado
     */
    record UsoDaSessao(Long pedidoItemId, Integer ordem) {
    }
}
