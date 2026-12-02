package com.cernecommerce.adapter.in.dtos.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * PDV UX parte 4 — prévia de reembolso ou troca. Mesmo cálculo da gravação, nada gravado. Todo valor
 * vem do servidor; o front só exibe.
 */
@Data
public class OperationPreviewResponseDTO {

    @Schema(description = "Itens estornados (reembolso) ou que saem do pedido (troca).", example = "20.73")
    private BigDecimal itemsAmount;

    @Schema(description = "Só troca: itens que entram. Zero no reembolso.", example = "36.98")
    private BigDecimal newItemsAmount;

    @Schema(description = "Cashback do cliente que seria estornado (0 sem cliente).", example = "0.62")
    private BigDecimal cashbackReversed;

    @Schema(description = "A loja devolve (reembolso, troca mais barata).", example = "20.73")
    private BigDecimal amountToCustomer;

    @Schema(description = "O cliente paga (troca mais cara).", example = "0")
    private BigDecimal amountFromCustomer;

    @Schema(description = "Forma em que o dinheiro sai/entra; no reembolso rateado, a da maior parcela. "
            + "Nula quando nenhum dinheiro se move.", example = "PIX")
    private String method;

    @Schema(description = "INFINITYPAY | CIELO | GAVETA | OUTRO; acompanha method.", example = "INFINITYPAY")
    private String destination;

    @Schema(description = "\"Esperado no caixa\" do caixa aberto de quem opera, antes; nulo sem caixa.",
            example = "120.73")
    private BigDecimal expectedCashBefore;

    @Schema(description = "\"Esperado no caixa\" depois da operação; nulo sem caixa.", example = "100.00")
    private BigDecimal expectedCashAfter;

    @Schema(description = "Por onde o dinheiro passa, uma linha por forma/destino, maior primeiro. Reembolso de "
            + "pedido pago em mais de uma forma tem mais de uma; a parte marcada aparece como MARCADO/OUTRO "
            + "(abate o marcado, não volta dinheiro).")
    private List<Allocation> allocations;

    @Data
    public static class Allocation {
        private String method;
        private String destination;
        private BigDecimal amount;
    }
}
