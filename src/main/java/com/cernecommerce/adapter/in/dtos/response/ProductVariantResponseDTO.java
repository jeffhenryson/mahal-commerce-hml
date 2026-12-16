package com.cernecommerce.adapter.in.dtos.response;

import lombok.Data;

import java.util.List;

@Data
public class ProductVariantResponseDTO {
    private Long id;
    private String sku;
    private boolean active;
    private List<ProductAttributeResponseDTO> attributes;

    /**
     * Precificação própria da variação (EST-F020). <b>Nula quando a variação herda o preço do
     * pai</b> — a ausência aqui é informação, não omissão: é assim que o cliente distingue
     * "tem preço próprio" de "usa o do pai".
     */
    private PricingResponseDTO pricing;

    /** Código de barras/EAN próprio da variação, quando cadastrado. */
    private String barcode;

    /** EST-F056 — foto própria da variação; nula quando ela usa a capa do produto. */
    private String imageUrl;

    /** PDV-F061 — já resolvido: a marcação da variação ou, sem ela, a do produto. */
    private boolean sessionCompraEssencia;

    /** PDV-F061 — já resolvido: a marcação da variação ou, sem ela, a do produto. */
    private boolean sessionItensPessoais;

    /** PDV-F062 — já resolvido: a marcação da variação ou, sem ela, a do produto. */
    private boolean sessionPromoEssencia;

    /** "Repor sozinha" — herdado do produto base: a configuração mora lá e vale para todas as variações. */
    private Boolean autoReplace;

    /** Herdado do produto base. Nulo = o sessionsPerUnit da lata. */
    private Integer autoReplaceLimit;

    /** V223 — "Controlar por caixas" nesta variação. */
    private Boolean boxControlled;

    /** V237 — cadastro da variação; estimado para as anteriores à migration. Empate se resolve pelo {@code id}. */
    private java.time.Instant createdAt;

    /** Unidades vendidas nos últimos 30 dias, com os mesmos status de venda da lista do catálogo; 0 sem venda. */
    private java.math.BigDecimal vendidos30d;

    /** V224 — caixas da variação; nulo quando não é controlada por caixas. */
    private StockBoxResponses.Summary boxSummary;
}
