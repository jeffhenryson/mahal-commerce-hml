package com.cernecommerce.core.domain.model.pedido;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Resumo agregado de vendas de um período (GET /orders/summary).
 *
 * <p>{@code ordersByStatus} mostra a distribuição completa dos pedidos do período, incluindo
 * {@link OrderStatus#CRIADO}/{@link OrderStatus#AGUARDANDO_PAGAMENTO}/{@link OrderStatus#CANCELADO}.
 * Já {@code totalRevenueNet}, {@code totalRevenueGross}, {@code averageTicket},
 * {@code revenueByChannel} e {@code dailyRevenue} só contam pedidos com pagamento confirmado —
 * {@link OrderStatus#PAGO} em diante, exceto {@link OrderStatus#REEMBOLSADO} — porque
 * {@link OrderStatus#CANCELADO}/{@link OrderStatus#REEMBOLSADO} não zeram os totais do pedido
 * (dinheiro nunca entrou, ou voltou), e contá-los aqui infla a receita com dinheiro que não existe.</p>
 */
public record OrderSummary(
        long totalOrders,
        BigDecimal totalRevenueNet,
        BigDecimal totalRevenueGross,
        BigDecimal averageTicket,
        Map<SalesChannel, BigDecimal> revenueByChannel,
        Map<OrderStatus, Long> ordersByStatus,
        BigDecimal cancelledOrRefundedRate,
        List<DailyRevenue> dailyRevenue,
        List<TopProduct> topProducts,
        BigDecimal promotionDiscountTotal,
        BigDecimal deliveryFeeTotal,
        BigDecimal serviceFeeTotal) {

    /**
     * {@code promotionDiscountTotal}: desconto de promoção por quantidade do período ("Promoções").
     * {@code deliveryFeeTotal} e {@code serviceFeeTotal}: frete e taxa de serviço dos mesmos pedidos de
     * {@code totalRevenueNet}. Ficam fora do líquido (PDV-F015), mas o cliente paga, então a soma das formas
     * de pagamento é líquido + frete + taxa.
     */
    public OrderSummary {
        promotionDiscountTotal = promotionDiscountTotal == null ? BigDecimal.ZERO : promotionDiscountTotal;
        deliveryFeeTotal = deliveryFeeTotal == null ? BigDecimal.ZERO : deliveryFeeTotal;
        serviceFeeTotal = serviceFeeTotal == null ? BigDecimal.ZERO : serviceFeeTotal;
    }

    public OrderSummary(long totalOrders, BigDecimal totalRevenueNet, BigDecimal totalRevenueGross,
            BigDecimal averageTicket, Map<SalesChannel, BigDecimal> revenueByChannel,
            Map<OrderStatus, Long> ordersByStatus, BigDecimal cancelledOrRefundedRate,
            List<DailyRevenue> dailyRevenue, List<TopProduct> topProducts, BigDecimal promotionDiscountTotal) {
        this(totalOrders, totalRevenueNet, totalRevenueGross, averageTicket, revenueByChannel, ordersByStatus,
                cancelledOrRefundedRate, dailyRevenue, topProducts, promotionDiscountTotal, BigDecimal.ZERO,
                BigDecimal.ZERO);
    }

    public OrderSummary(long totalOrders, BigDecimal totalRevenueNet, BigDecimal totalRevenueGross,
            BigDecimal averageTicket, Map<SalesChannel, BigDecimal> revenueByChannel,
            Map<OrderStatus, Long> ordersByStatus, BigDecimal cancelledOrRefundedRate,
            List<DailyRevenue> dailyRevenue, List<TopProduct> topProducts) {
        this(totalOrders, totalRevenueNet, totalRevenueGross, averageTicket, revenueByChannel, ordersByStatus,
                cancelledOrRefundedRate, dailyRevenue, topProducts, BigDecimal.ZERO);
    }

    public record DailyRevenue(LocalDate date, BigDecimal revenue, long orderCount) {}

    /**
     * {@code productName} cai para o próprio {@code sku} quando o produto foi renomeado ou
     * excluído depois da venda — não há FK entre item de pedido e produto, o item congela o sku
     * no instante da venda. Sessão de narguilé e adicional de sessão não têm produto no catálogo:
     * o nome sai de {@link #nomeLegivel} (nunca o código {@code SESS-2}).
     */
    public record TopProduct(String sku, String productName, BigDecimal quantitySold, BigDecimal revenue,
            Kind kind) {

        public TopProduct {
            kind = kind == null ? Kind.of(sku) : kind;
        }

        public TopProduct(String sku, String productName, BigDecimal quantitySold, BigDecimal revenue) {
            this(sku, productName, quantitySold, revenue, null);
        }

        /**
         * O que foi vendido. {@code SESSAO}: SKU sintético {@code SESS-*} da sessão do cardápio da mesa
         * ({@code SessionTier}, {@code SessionModality}); {@code ADICIONAL}: {@code ADIC-*}
         * ({@code SessionAddon}). O resto é produto do catálogo.
         */
        public enum Kind {
            /**
             * {@code ESSENCIA} só existe como filtro do ranking (sabores mais usados nas sessões do salão,
             * {@code comanda_item.essence_sku}); nenhum SKU de item de pedido é classificado assim.
             */
            PRODUTO, SESSAO, ADICIONAL, ESSENCIA;

            public static final String SESSAO_PREFIX = "SESS-";
            public static final String ADICIONAL_PREFIX = "ADIC-";

            public static Kind of(String sku) {
                if (sku == null) return PRODUTO;
                if (sku.startsWith(SESSAO_PREFIX)) return SESSAO;
                if (sku.startsWith(ADICIONAL_PREFIX)) return ADICIONAL;
                return PRODUTO;
            }
        }

        /** Nome que a sessão leva em qualquer ranking, com ou sem faixa. */
        public static final String NOME_SESSAO = "Sessão de narguilé";

        /**
         * Nome para exibir. Produto: o do catálogo, ou o congelado no item, ou o SKU. Sessão: "Sessão de
         * narguilé · Premium" a partir do nome congelado no item ("Sessão Premium + vaso grande"),
         * sem adicionais nem observações — elas variam venda a venda e não mudam o que foi vendido.
         * Adicional: o nome congelado no item.
         */
        public static String nomeLegivel(String sku, String catalogName, String itemName) {
            Kind kind = Kind.of(sku);
            if (kind == Kind.PRODUTO) {
                return firstNonBlank(catalogName, itemName, sku);
            }
            // Item antigo pode ter congelado o próprio SKU como nome: esse "nome" não serve.
            String nomeDoItem = itemName == null || Kind.of(itemName.trim()) != Kind.PRODUTO ? null : itemName;
            if (kind == Kind.ADICIONAL) {
                String nome = firstNonBlank(nomeDoItem, null, null);
                return nome == null ? "Adicional de sessão" : nome;
            }
            String faixa = faixaDaSessao(nomeDoItem);
            return faixa == null ? NOME_SESSAO : NOME_SESSAO + " · " + faixa;
        }

        /** "Sessão Premium + vaso grande" → "Premium"; "Sessão (itens pessoais)" → "itens pessoais". */
        static String faixaDaSessao(String itemName) {
            if (itemName == null) return null;
            String base = itemName.split(" \\+ ", 2)[0].trim();
            if (base.regionMatches(true, 0, "Sessão", 0, 6)) base = base.substring(6).trim();
            String modalidade = null;
            int abre = base.indexOf('(');
            int fecha = base.indexOf(')', abre + 1);
            if (abre >= 0 && fecha > abre) {
                modalidade = base.substring(abre + 1, fecha).trim();
                base = base.substring(0, abre).trim();
            }
            if (!base.isEmpty()) return base;
            return modalidade == null || modalidade.isEmpty() ? null : modalidade;
        }

        private static String firstNonBlank(String a, String b, String c) {
            if (a != null && !a.isBlank()) return a;
            if (b != null && !b.isBlank()) return b;
            return c;
        }
    }
}
