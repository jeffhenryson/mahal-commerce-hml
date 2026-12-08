package com.cernecommerce.core.ports.in;

import com.cernecommerce.core.domain.model.pedido.MarginSummary;
import com.cernecommerce.core.domain.model.pedido.OrderStatus;
import com.cernecommerce.core.domain.model.pedido.OrderSummary;
import com.cernecommerce.core.domain.model.pedido.SalesChannel;

import java.time.Instant;
import java.util.List;

/**
 * Port de entrada do resumo agregado de vendas (GET /orders/summary).
 *
 * <p>Separado de {@link OrderUseCase} de propósito: agregação de relatório é só leitura, sem
 * efeito colateral no ciclo de vida do pedido, ortogonal às dependências que {@code OrderService}
 * já carrega (estoque, pagamento, cashback).</p>
 */
public interface OrderReportUseCase {

    /**
     * Resumo agregado de vendas do período. {@code from}/{@code to} são obrigatórios — agregação
     * sem limite de período é a consulta mais cara do domínio.
     *
     * @throws com.cernecommerce.core.domain.exception.pedido.InvalidReportPeriodException se
     *         {@code from} for depois de {@code to}, ou o intervalo exceder o teto permitido
     */
    default OrderSummary getSummary(SalesChannel channel, OrderStatus status, Long customerId,
            Instant from, Instant to) {
        return getSummary(channel, status, customerId, null, from, to);
    }

    /** Pendência 9 — com o filtro opcional de depósito. */
    OrderSummary getSummary(SalesChannel channel, OrderStatus status, Long customerId, String warehouseCode,
            Instant from, Instant to);

    /**
     * Top N produtos por receita ou quantidade vendida (GET /orders/analytics/top-products).
     * Diferente de {@link #getSummary}, {@code from}/{@code to} são opcionais: nulos significam
     * histórico completo (usado para "best seller da loja"), sem o teto de período que
     * {@code getSummary} aplica — pedir o histórico inteiro é o próprio caso de uso, então não há
     * o que limitar.
     */
    default List<OrderSummary.TopProduct> getTopProducts(SalesChannel channel, OrderStatus status,
            Long customerId, Instant from, Instant to, int limit, boolean byQuantity) {
        return getTopProducts(channel, status, customerId, from, to, limit, byQuantity, null);
    }

    /** Igual, filtrando produtos ou sessões de narguilé ({@code kind}; {@code null} = tudo). */
    List<OrderSummary.TopProduct> getTopProducts(SalesChannel channel, OrderStatus status,
            Long customerId, Instant from, Instant to, int limit, boolean byQuantity,
            OrderSummary.TopProduct.Kind kind);

    /**
     * Carrossel "Mais vendidos" do Dashboard: o ranking de {@link #getTopProducts} com catálogo, estoque e
     * tendência. {@code kind = ESSENCIA} ranqueia os sabores mais usados nas sessões. Sessão sai com o nome
     * da faixa ("Sessão de narguilé · Premium"), nunca {@code SESS-2}. Com {@code previousFrom}/
     * {@code previousTo}, cada item traz a posição no período anterior (nula = fora do top
     * {@link #PREVIOUS_RANKING_DEPTH}). Empate: desempata pelo outro critério (faturamento ↔ quantidade).
     */
    List<com.cernecommerce.core.domain.model.pedido.TopSeller> getTopSellers(SalesChannel channel, Long customerId,
            Instant from, Instant to, int limit, boolean byQuantity, OrderSummary.TopProduct.Kind kind,
            Instant previousFrom, Instant previousTo);

    /** Até que posição do período anterior se procura o item para a seta de tendência. */
    int PREVIOUS_RANKING_DEPTH = 50;

    /**
     * Relatório de margem agregado do período (FIN-F003, {@code GET /financeiro/margem}).
     * {@code from}/{@code to} são obrigatórios, mesma regra de teto de {@link #getSummary}.
     *
     * @throws com.cernecommerce.core.domain.exception.pedido.InvalidReportPeriodException se
     *         {@code from} for depois de {@code to}, ou o intervalo exceder o teto permitido
     */
    default MarginSummary getMarginReport(SalesChannel channel, String warehouseCode, Instant from, Instant to) {
        return getMarginReport(channel, warehouseCode, from, to, 10);
    }

    /** Pendência 9 — {@code topProductsByMargin} com até {@code limit} itens (1 a 50). */
    MarginSummary getMarginReport(SalesChannel channel, String warehouseCode, Instant from, Instant to, int limit);
}
