package com.cernecommerce.core.service;

import com.cernecommerce.core.domain.exception.pedido.InvalidReportPeriodException;
import com.cernecommerce.core.domain.model.pedido.MarginSummary;
import com.cernecommerce.core.domain.model.pedido.OrderStatus;
import com.cernecommerce.core.domain.model.pedido.OrderSummary;
import com.cernecommerce.core.domain.model.pedido.SalesChannel;
import com.cernecommerce.core.domain.model.pedido.TopSeller;
import com.cernecommerce.core.ports.in.OrderReportUseCase;
import com.cernecommerce.core.ports.out.pedido.OrderReportRepository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public class OrderReportService implements OrderReportUseCase {

    private static final int TOP_PRODUCTS_LIMIT = 10;

    /** Teto de intervalo — sem rate limit de verdade no projeto ainda, é a única defesa contra a
     * consulta mais cara do domínio (mesma preocupação registrada, mas não resolvida, no domínio
     * financeiro). */
    private static final long MAX_RANGE_DAYS = 366;

    private final OrderReportRepository orderReportRepository;

    public OrderReportService(OrderReportRepository orderReportRepository) {
        this.orderReportRepository = orderReportRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public OrderSummary getSummary(SalesChannel channel, OrderStatus status, Long customerId, String warehouseCode,
            Instant from, Instant to) {
        validatePeriod(from, to);
        return orderReportRepository.summarize(channel, status, customerId, warehouseCode, from, to,
                TOP_PRODUCTS_LIMIT);
    }

    @Override
    @Transactional(readOnly = true)
    public List<OrderSummary.TopProduct> getTopProducts(SalesChannel channel, OrderStatus status,
            Long customerId, Instant from, Instant to, int limit, boolean byQuantity,
            OrderSummary.TopProduct.Kind kind) {
        // from/to omitidos → histórico completo (EST-Vendas: "best seller da loja"). Diferente de
        // getSummary, sem teto de MAX_RANGE_DAYS quando algum lado é omitido — pedir o histórico
        // inteiro é o próprio pedido, não um acidente a defender; o teto só se aplica quando os
        // dois lados vieram explícitos.
        boolean explicitPeriod = from != null && to != null;
        Instant effectiveFrom = from != null ? from : Instant.EPOCH;
        Instant effectiveTo = to != null ? to : Instant.now();
        if (explicitPeriod) {
            validatePeriod(from, to);
        } else if (effectiveFrom.isAfter(effectiveTo)) {
            throw new InvalidReportPeriodException("'from' não pode ser depois de 'to'");
        }
        return orderReportRepository.findTopProducts(channel, status, customerId, effectiveFrom,
                effectiveTo, limit, byQuantity, kind);
    }

    @Override
    @Transactional(readOnly = true)
    public MarginSummary getMarginReport(SalesChannel channel, String warehouseCode, Instant from, Instant to,
            int limit) {
        validatePeriod(from, to);
        if (limit < 1 || limit > 50) {
            throw new InvalidReportPeriodException("limit deve estar entre 1 e 50");
        }
        MarginSummary resumo = orderReportRepository.summarizeMargin(channel, warehouseCode, from, to, limit);
        if (resumo == null || resumo.topProductsByMargin() == null || resumo.topProductsByMargin().isEmpty()) {
            return resumo;
        }
        Map<String, TopSeller.CatalogInfo> catalogo = orderReportRepository.catalogInfo(
                resumo.topProductsByMargin().stream().map(MarginSummary.MarginByProduct::sku).toList());
        if (catalogo == null || catalogo.values().stream().noneMatch(TopSeller.CatalogInfo::testProduct)) {
            return resumo;
        }
        return resumo.withTopProductsByMargin(resumo.topProductsByMargin().stream()
                .map(m -> {
                    TopSeller.CatalogInfo info = catalogo.get(m.sku());
                    return new MarginSummary.MarginByProduct(m.sku(), m.productName(), m.quantitySold(), m.margin(),
                            info != null && info.testProduct());
                }).toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<TopSeller> getTopSellers(SalesChannel channel, Long customerId, Instant from, Instant to, int limit,
            boolean byQuantity, OrderSummary.TopProduct.Kind kind, Instant previousFrom, Instant previousTo) {
        List<OrderSummary.TopProduct> atual = ranking(channel, customerId, from, to, limit, byQuantity, kind);
        Map<String, Integer> posicaoAnterior = new HashMap<>();
        if (previousFrom != null && previousTo != null) {
            List<OrderSummary.TopProduct> anterior = ranking(channel, customerId, previousFrom, previousTo,
                    PREVIOUS_RANKING_DEPTH, byQuantity, kind);
            for (int i = 0; i < anterior.size(); i++) {
                posicaoAnterior.putIfAbsent(anterior.get(i).sku(), i + 1);
            }
        }
        Map<String, TopSeller.CatalogInfo> catalogo = orderReportRepository.catalogInfo(atual.stream()
                .filter(p -> p.kind() == OrderSummary.TopProduct.Kind.PRODUTO
                        || p.kind() == OrderSummary.TopProduct.Kind.ESSENCIA)
                .map(OrderSummary.TopProduct::sku).toList());
        Map<Long, String> faixas = orderReportRepository.sessionTierNames(atual.stream()
                .map(p -> faixaId(p.sku())).filter(Objects::nonNull).toList());

        List<TopSeller> out = new ArrayList<>();
        for (OrderSummary.TopProduct p : atual) {
            TopSeller.CatalogInfo info = catalogo.get(p.sku());
            OrderSummary.TopProduct item = p;
            // get(null) estoura em mapa imutável: SKU que não é de sessão nem consulta.
            Long faixaId = faixaId(p.sku());
            String faixa = faixaId == null ? null : faixas.get(faixaId);
            // Item antigo congelou "SESS-2" como nome e o nome legível ficou sem faixa: a faixa vem do cadastro.
            if (faixa != null && OrderSummary.TopProduct.NOME_SESSAO.equals(p.productName())) {
                item = new OrderSummary.TopProduct(p.sku(), OrderSummary.TopProduct.NOME_SESSAO + " · " + faixa,
                        p.quantitySold(), p.revenue(), p.kind());
            }
            TopSeller.Type tipo = switch (p.kind()) {
                case PRODUTO -> TopSeller.Type.PRODUTO;
                case SESSAO, ADICIONAL -> TopSeller.Type.SESSAO;
                case ESSENCIA -> TopSeller.Type.ESSENCIA;
            };
            boolean comEstoque = tipo == TopSeller.Type.PRODUTO;
            out.add(new TopSeller(item, tipo,
                    info == null ? null : info.imageUrl(), info == null ? null : info.brand(),
                    info == null ? null : info.categoryName(),
                    comEstoque && info != null ? info.stock() : null,
                    comEstoque && info != null ? info.minStock() : null,
                    comEstoque && info != null ? info.criticalStock() : null,
                    posicaoAnterior.get(p.sku()), info != null && info.testProduct()));
        }
        return out;
    }

    private List<OrderSummary.TopProduct> ranking(SalesChannel channel, Long customerId, Instant from, Instant to,
            int limit, boolean byQuantity, OrderSummary.TopProduct.Kind kind) {
        if (kind == OrderSummary.TopProduct.Kind.ESSENCIA) {
            checkPeriod(from, to);
            return orderReportRepository.findTopEssences(channel, customerId, from, to, limit, byQuantity);
        }
        return getTopProducts(channel, null, customerId, from, to, limit, byQuantity, kind);
    }

    /** {@code SESS-12} → 12; qualquer outro SKU → nulo. */
    static Long faixaId(String sku) {
        if (sku == null || !sku.startsWith(OrderSummary.TopProduct.Kind.SESSAO_PREFIX)) {
            return null;
        }
        try {
            return Long.valueOf(sku.substring(OrderSummary.TopProduct.Kind.SESSAO_PREFIX.length()));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Package-private: as análises de vendas (SalesAnalyticsService) usam o mesmo teto. */
    static void checkPeriod(Instant from, Instant to) {
        if (from == null || to == null) {
            throw new InvalidReportPeriodException("'from' e 'to' são obrigatórios");
        }
        if (from.isAfter(to)) {
            throw new InvalidReportPeriodException("'from' não pode ser depois de 'to'");
        }
        if (Duration.between(from, to).toDays() > MAX_RANGE_DAYS) {
            throw new InvalidReportPeriodException("Intervalo máximo permitido: " + MAX_RANGE_DAYS + " dias");
        }
    }

    private void validatePeriod(Instant from, Instant to) {
        checkPeriod(from, to);
    }
}
