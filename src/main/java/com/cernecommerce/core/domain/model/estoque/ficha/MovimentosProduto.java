package com.cernecommerce.core.domain.model.estoque.ficha;

import com.cernecommerce.core.domain.model.estoque.caixa.OrigemCaixa;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Página de movimentações da ficha rápida ({@code GET /estoque/products/{sku}/movimentos}, fatia D3 do
 * PROMPT_BACKEND_CRM_FICHAS), da mais nova para a mais antiga.
 *
 * @param destaque nulo sem {@code destacarPedidoId} ou quando o pedido não aparece com estes filtros
 */
public record MovimentosProduto(List<MovimentoProduto> content, int page, int size, long totalElements,
        int totalPages, DestaqueMovimento destaque) {

    /** @param indices posições em {@code content} com movimentações do pedido */
    public record DestaqueMovimento(int page, List<Integer> indices) {
    }

    /**
     * Os campos de {@code StockMovementResponseDTO} e o que a ficha acrescenta.
     *
     * @param id           o número da movimentação; na sessão, o texto {@code venda-} e o item do pedido, que não é
     *                     movimentação e não abre o detalhe de uma
     * @param unitCost     nulo sem {@code ESTOQUE_COST_READ}
     * @param orderId      nulo fora de venda e quando a comanda não diz qual dos pedidos dela cobrou
     * @param customerName nulo sem {@code CRM_CUSTOMER_READ}
     * @param origemCaixas de que caixas saiu ({@code code} nulo = avulsa); nulo = sem registro
     */
    public record MovimentoProduto(Object id, String sku, String productName, String variantLabel,
            String warehouseCode, String type, BigDecimal quantity, String reason, String username,
            Instant createdAt, String lotCode, BigDecimal unitCost, String unit, String originType, Long originId,
            Long goodsReceiptId, BigDecimal balanceBefore, BigDecimal balanceAfter, CategoriaMovimento categoria,
            Long orderId, String orderNumber, Long customerId, String customerName,
            List<OrigemCaixa> origemCaixas) {

        private MovimentoProduto visivel(boolean custo, boolean cliente) {
            return new MovimentoProduto(id, sku, productName, variantLabel, warehouseCode, type, quantity, reason,
                    username, createdAt, lotCode, custo ? unitCost : null, unit, originType, originId,
                    goodsReceiptId, balanceBefore, balanceAfter, categoria, orderId, orderNumber, customerId,
                    cliente ? customerName : null, origemCaixas);
        }
    }

    /** Apaga o que quem pediu não pode ver. */
    public MovimentosProduto visivel(boolean custo, boolean cliente) {
        return new MovimentosProduto(content.stream().map(m -> m.visivel(custo, cliente)).toList(), page, size,
                totalElements, totalPages, destaque);
    }
}
