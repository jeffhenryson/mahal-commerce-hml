package com.cernecommerce.core.domain.model.estoque.teste;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Uma linha de {@code stock_movement} de um SKU do produto em teste, já classificada (§2 do prompt). A
 * transferência entre depósitos não chega aqui: o escopo é a loja inteira.
 *
 * @param origem        chave da venda para casar a devolução ({@code ORDER:12}, {@code COMANDA:7}); nula quando
 *                      não há
 * @param custoUnitario {@code unit_cost} da ENTRADA (lote); nulo sem custo informado
 * @param precoUnitario preço líquido por unidade da venda; nulo quando não deu para achar o item
 * @param pedidoId      pedido da venda (ticket médio); nulo quando não há
 * @param pedidoTotal   total desse pedido
 */
public record MovimentoTeste(String sku, Instant em, Classe classe, BigDecimal quantidade, String origem,
        BigDecimal custoUnitario, BigDecimal precoUnitario, Long pedidoId, BigDecimal pedidoTotal) {

    public enum Classe {
        /** Entrada que forma o lote (compra, NF-e, ajuste de entrada, estoque inicial). */
        LOTE,
        /** SAIDA de venda (pedido, comanda, reserva do marketplace). */
        VENDA,
        /** ENTRADA de reembolso, estorno ou cancelamento: desfaz a venda mais recente da mesma origem. */
        DEVOLUCAO,
        /** Saída que não é venda: consome a unidade mais antiga sem gerar tempo. */
        FORA_DE_VENDA
    }

    public static MovimentoTeste lote(String sku, Instant em, BigDecimal quantidade, BigDecimal custoUnitario) {
        return new MovimentoTeste(sku, em, Classe.LOTE, quantidade, null, custoUnitario, null, null, null);
    }

    public static MovimentoTeste venda(String sku, Instant em, BigDecimal quantidade, String origem,
            BigDecimal precoUnitario, Long pedidoId, BigDecimal pedidoTotal) {
        return new MovimentoTeste(sku, em, Classe.VENDA, quantidade, origem, null, precoUnitario, pedidoId,
                pedidoTotal);
    }

    public static MovimentoTeste devolucao(String sku, Instant em, BigDecimal quantidade, String origem) {
        return new MovimentoTeste(sku, em, Classe.DEVOLUCAO, quantidade, origem, null, null, null, null);
    }

    public static MovimentoTeste foraDeVenda(String sku, Instant em, BigDecimal quantidade) {
        return new MovimentoTeste(sku, em, Classe.FORA_DE_VENDA, quantidade, null, null, null, null, null);
    }
}
