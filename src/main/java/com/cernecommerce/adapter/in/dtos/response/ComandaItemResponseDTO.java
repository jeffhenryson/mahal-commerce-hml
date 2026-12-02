package com.cernecommerce.adapter.in.dtos.response;

import com.cernecommerce.core.domain.model.pdv.Charcoal;
import com.cernecommerce.core.domain.model.pdv.SessionStatus;
import com.cernecommerce.core.domain.model.pedido.ConsumptionMode;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Data
public class ComandaItemResponseDTO {

    private Long id;
    private String sku;
    private String productName;
    private BigDecimal quantity;
    private BigDecimal unitPrice;
    private BigDecimal costPrice;
    private BigDecimal subtotal;
    private Instant addedAt;

    @Schema(description = "Por que a linha existe: NORMAL, OPEN_ROSH, SABOR_EXTRA, TROCA (PDV-F010), "
            + "SESSAO ou ROSH_EXTRA (cardápio de sessão, PDV-F021). Sem isto a tela não sabe quais "
            + "linhas aceitam troca de sabor.")
    // PDV-C010 — enum, não String: era assimétrico com AddComandaItemRequest.mode, que já é o
    // enum, e o cliente mantinha o tipo à mão em vez de gerá-lo do OpenAPI.
    private ConsumptionMode mode;

    @Schema(description = "Linha a preço zero que ainda baixou estoque. Campo próprio, não "
            + "inferido de unitPrice = 0 — um desconto de 100% dá o mesmo zero.")
    private boolean courtesy;

    @Schema(description = "Linha de origem nesta comanda. Preenchido em SABOR_EXTRA e TROCA.")
    private Long linkedItemId;

    @Schema(description = "Registro do setup da mesa — narguilé, filtro, qual pinça (PDV-F011). "
            + "Texto opaco, sem efeito em preço. Nulo quando nada foi registrado.")
    private String notes;

    @Schema(description = "Parcela de unitPrice que veio de acréscimo manual no open rosh "
            + "(PDV-F011). Campo próprio porque unitPrice já é a soma: sem ele não há como "
            + "separar o que era preço-base do que foi cobrado a mais. Nulo na maioria das linhas.")
    private BigDecimal surchargeAmount;

    /**
     * PDV-F017 — o pedido que já cobrou esta linha numa conta dividida. Nulo é a linha em aberto, e
     * é a soma delas que o {@code runningTotal} da comanda devolve.
     */
    @Schema(description = "Pedido que já cobrou esta linha (conta dividida, PDV-F017). Nulo = ainda "
            + "em aberto; o runningTotal da comanda soma apenas as linhas nulas.", example = "1042")
    private Long closedInOrderId;

    @Schema(description = "Qual uso da lata aberta esta linha foi, no instante do lançamento "
            + "(EST-F027) — com packageSessionsPerUnit, é o \"3 de 5\" da tela, sem uma segunda "
            + "chamada por linha. Nulo quando a linha baixou uma unidade inteira: produto que não "
            + "é vendido por sessão, ou sem sessionsPerUnit no cadastro.", example = "3")
    private Integer packageUses;

    @Schema(description = "Quantas sessões a lata desta linha rendia (EST-F027). Cópia do cadastro "
            + "no momento da abertura: editar sessionsPerUnit no catálogo não reescreve o "
            + "histórico.", example = "5")
    private Integer packageSessionsPerUnit;

    @Schema(description = "PDV-F042 — SKU do sabor do catálogo que a sessão do cardápio queimou. Nulo na "
            + "sessão só em texto e em linha de catálogo (o próprio sku já é o produto).",
            example = "ZOMO-BLUEBERRY")
    private String essenciaSku;

    @Schema(description = "PDV-F051 — 2º sabor da sessão mesclada; nulo com um sabor só.", example = "ZIGY-MENTA")
    private String essenciaSku2;

    @Schema(description = "PDV-F044 — true só no 2º rosh (ROSH_EXTRA) do duplo lançado sem sabor e ainda no "
            + "salão: espera NA_FILA, sem baixar estoque, até PUT …/itens/{itemId}/rosh-sabor. False no resto.")
    private boolean essenciaPendente;

    // PDV-F019 — kit montável. Nulos para linha avulsa; subtotal continua bruto.
    private String kitBundleId;
    private Long kitTemplateId;
    private BigDecimal kitDiscountAmount;

    @Schema(description = "Promoção por quantidade aplicada na linha (a de maior desconto). Recalculada pelo servidor "
            + "a cada item que entra ou sai da mesa. Nulo sem promoção.")
    private Long promotionId;

    @Schema(description = "Nome da regra de promoção por quantidade.", example = "Seda — leve 4 por R$ 10")
    private String promotionName;

    @Schema(description = "Desconto de promoção por quantidade nesta linha (zero sem promoção). Já sai do runningTotal.")
    private BigDecimal promotionDiscountAmount;

    @Schema(description = "Onde está a sessão no salão (PDV-F023): NA_FILA, PREPARANDO, ENTREGUE ou "
            + "RECOLHIDO. Só em SESSAO/ROSH_EXTRA; nulo em linha de catálogo.")
    private SessionStatus sessionStatus;

    @Schema(description = "Início do tempo de mesa. Nulo enquanto NA_FILA.")
    private Instant startedAt;
    private Instant deliveredAt;
    private Instant collectedAt;

    @Schema(description = "PDV-F034 — a sessão foi ao salão antes de paga. Com closedInOrderId nulo, "
            + "ainda está a receber: o front destaca a linha.")
    private boolean pagarNoFinal;

    @Schema(description = "PDV-C036 — a sessão foi servida e o cliente desistiu sem pagar. A linha fica no "
            + "histórico, recolhida e a R$ 0 (courtesy=true), fora da conta e do cupom.")
    private boolean withdrawn;

    @Schema(description = "PDV-C036 — motivo da desistência. Nulo fora de desistência.",
            example = "Cliente foi embora sem pagar")
    private String withdrawnReason;

    @Schema(description = "PDV-C036 — quem registrou a desistência.")
    private String withdrawnBy;

    @Schema(description = "Faixa da sessão (SESSAO/ROSH_EXTRA), lida do SKU SESS-{id} (PDV-F027). "
            + "Nulo em linha de catálogo.", example = "1")
    private Long tierId;

    @Schema(description = "Sabor da sessão, sem o sufixo de vaso (PDV-F027). Nulo em linha de catálogo.",
            example = "Sence Menta")
    private String essencia;

    @Schema(description = "Sessão no vaso grande (PDV-F027). Base do \"repetir sessão\".")
    private boolean vasoGrande;

    @Schema(description = "Carvão da sessão (CUBO ou JUMBO) (PDV-F024).")
    private Charcoal carvao;

    @Schema(description = "PDV-F057 — o jumbo saiu de cortesia, sem o acréscimo. Sempre false fora de JUMBO.")
    private boolean carvaoCortesia;

    @Schema(description = "PDV-F060 — compra na loja lançada na conta da mesa: cobrada junto com a sessão "
            + "paga no final e fora da base da taxa de serviço.")
    private boolean compraNaLoja;

    @Schema(description = "PDV-F060 — desconto da linha de compra na loja (kit montável do caixa). Nulo sem "
            + "desconto.")
    private BigDecimal storeDiscountAmount;

    @Schema(description = "PDV-F061 — modalidade da linha de sessão: PADRAO, COMPRA_ESSENCIA, ITENS_PESSOAIS, PROMO_ESSENCIA (PDV-F062) "
            + "ou ESSENCIA_CLIENTE (PDV-F064). Nulo nas linhas que não são sessão; ausente nas sessões antigas (= PADRAO).")
    private String modalidade;

    @Schema(description = "PDV-F064 — na sessão ESSENCIA_CLIENTE, o item de pedido do pacote que o cliente trouxe. "
            + "Nulo nas outras linhas.", nullable = true)
    private Long pedidoItemId;

    @Schema(description = "PDV-F064 — na sessão ESSENCIA_CLIENTE, o número deste uso no pacote (1, 2, …), contando "
            + "os usos não estornados até ele. Nulo nas outras linhas e quando o uso foi estornado.", nullable = true)
    private Integer essenciaClienteUso;

    @Schema(description = "PDV-F061 — por que a linha (que não é rosh) está ligada à sessão de linkedItemId: "
            + "PACOTE_ESSENCIA (o pacote da compra de essência) ou ADICIONAL (adicional incluído com a sessão "
            + "já paga).")
    private String vinculoSessao;

    @Schema(description = "PDV-F061 — o pacote do sabor principal que vem no kit de itens pessoais, a R$ 0 "
            + "(vinculoSessao PACOTE_ESSENCIA).")
    private boolean incluso;

    @Schema(description = "Adicionais pagos cobrados nesta sessão, com o preço da época (PDV-F024). "
            + "Vazio fora de sessão do cardápio.")
    private List<ComandaItemAddonResponseDTO> adicionais = List.of();

    @Schema(description = "Linha de categoria fora dos benefícios "
            + "(cigarros, palheiros…), carimbada no lançamento: não gera cashback e sai da base do desconto do "
            + "chefe e do resgate no fechamento da mesa.")
    private boolean cashbackExcluded;
}
