package com.cernecommerce.adapter.in.dtos.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Data
public class ComandaResponseDTO {

    private Long id;
    private Long sessionId;
    private String warehouseCode;
    private String tableOrCustomerLabel;

    @Schema(description = "Cliente do CRM vinculado à mesa (PDV-F010). Nulo em mesa sem vínculo.")
    private Long customerId;

    @Schema(description = "Nome do cliente vinculado, resolvido no CRM. Nulo em mesa sem vínculo.")
    private String customerName;

    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    @Schema(description = "V231 — cliente \"de olho\": só nas respostas internas, e ausente sem marcação ativa.",
            nullable = true)
    private com.cernecommerce.core.domain.model.crm.AtencaoResumo atencao;

    private String status;
    private List<ComandaItemResponseDTO> items;

    @Schema(description = "Soma dos subtotais dos itens já lançados.")
    private BigDecimal runningTotal;

    @Schema(description = "Desconto de promoção por quantidade nas linhas em aberto (\"Promoções −R$ X\"). O runningTotal já sai líquido dele.")
    private BigDecimal promotionDiscountTotal;

    @Schema(description = "PDV-F063 — a receber no encerramento: sessões pagas no final (e roshs cobráveis delas) "
            + "e compra na loja deixada na conta, ainda sem pedido. Já incluído no runningTotal.", example = "70.00")
    private BigDecimal amountReceivable;

    @Schema(description = "Preenchido só depois do fechamento — o pedido gerado a partir dos itens.")
    private Long orderId;

    private String openedBy;
    private Instant openedAt;
    private Instant closedAt;

    // ── PDV-F029: histórico — preenchidos em GET /pdv/comandas/history e /{id} ──────────────

    @Schema(description = "Quem fechou, finalizou ou cancelou a mesa. \"system\" na varredura automática.")
    private String closedBy;

    @Schema(description = "Minutos entre abertura e encerramento. Nulo enquanto ABERTA.")
    private Long durationMinutes;

    @Schema(description = "Motivo do cancelamento, se CANCELADA e informado.")
    private String cancelReason;

    @Schema(description = "Pedidos MESA gerados por /close, inclusive os parciais.")
    private List<Long> orderIds;

    @Schema(description = "Soma do totalPayable dos pedidos não reembolsados.")
    private BigDecimal totalPaid;

    private BigDecimal serviceFeeTotal;
    private BigDecimal discountTotal;

    @Schema(description = "Custo das linhas de cortesia (quantidade × custo congelado). A cortesia é gravada a preço zero, então o valor de venda não existe.")
    private BigDecimal courtesyTotal;

    @Schema(description = "Sessões de narguilé (linhas SESSAO) da mesa.")
    private Integer sessionsCount;

    @Schema(description = "Só em GET /pdv/comandas/{id}: os pedidos gerados, com os pagamentos.")
    private List<ComandaOrder> orders;

    // ── PDV-F035: linha do tempo — só em GET /pdv/comandas/{id} ─────────────────────────────

    @Schema(description = "Só em GET /pdv/comandas/{id}: a linha do tempo de cada sessão da mesa.")
    private List<ComandaSessionTimelineDTO> sessions;

    @Schema(description = "Minutos da abertura da mesa à 1ª sessão lançada. Nulo sem sessão.")
    private Long aberturaAtePrimeiraSessaoMin;

    @Schema(description = "Minutos do último recolhimento ao encerramento. Nulo enquanto ABERTA ou com sessão no salão.")
    private Long ultimoRecolhimentoAteEncerramentoMin;

    // ── PDV-F036: "comprou na loja?" ─────────────────────────────────────────────────────────

    @Schema(description = "O cliente comprou algo na loja? Nulo = não respondido.")
    private Boolean boughtInStore;
    private String boughtInStoreBy;
    private Instant boughtInStoreAt;

    @Data
    public static class ComandaOrder {
        private Long id;
        private String orderNumber;
        private Instant closedAt;
        private BigDecimal totalPayable;
        private String status;
        private List<OrderPaymentResponseDTO> payments;
    }
}
