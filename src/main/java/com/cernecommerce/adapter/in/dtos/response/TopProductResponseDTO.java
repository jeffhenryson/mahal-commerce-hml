package com.cernecommerce.adapter.in.dtos.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class TopProductResponseDTO {

    private String sku;

    @Schema(description = "Nome do catálogo; sem ele, o nome congelado no item, e só por último o SKU. "
            + "Sessão: \"Sessão de narguilé · <faixa>\".")
    private String productName;

    private BigDecimal quantitySold;
    private BigDecimal revenue;

    @Schema(description = "PRODUTO (catálogo), SESSAO (sessão de narguilé, SKU SESS-*) ou ADICIONAL "
            + "(adicional de sessão, SKU ADIC-*). Sessão e adicional chegam com nome legível em productName, "
            + "nunca com o SKU. ESSENCIA: sabor usado nas sessões (kind=ESSENCIA).",
            allowableValues = {"PRODUTO", "SESSAO", "ADICIONAL", "ESSENCIA"})
    private String kind;

    // ── Carrossel "Mais vendidos" do Dashboard ────────────────────────────────────────────────────

    @Schema(description = "Aba do carrossel: PRODUTO (balcão/app), SESSAO (sessão e adicional do salão) ou "
            + "ESSENCIA (sabor mais usado nas sessões)", allowableValues = {"PRODUTO", "SESSAO", "ESSENCIA"})
    private String tipo;

    @Schema(description = "Capa do produto (a da variação, se tiver). Nulo em sessão e sem foto: a tela mostra a "
            + "inicial do nome.")
    private String imageUrl;

    private String brand;

    @Schema(description = "Nome da categoria do produto")
    private String categoryName;

    @Schema(description = "Saldo disponível (físico − reservado) somado nos depósitos. Nulo fora da aba Produtos e "
            + "em SKU sem saldo (kit de receita).")
    private BigDecimal estoque;

    @Schema(description = "Estoque mínimo (ponto de reposição). Nulo sem ponto cadastrado: sem cor de alerta.")
    private BigDecimal estoqueMinimo;

    @Schema(description = "Nível crítico do ponto de reposição, quando cadastrado")
    private BigDecimal estoqueCritico;

    @Schema(description = "Posição (1 = primeiro) no período anterior (prevFrom/prevTo). Nulo = novo no ranking, ou "
            + "período anterior não informado.")
    private Integer posicaoAnterior;

    /** Produto em teste (ou variação de um): selo "Em teste" no carrossel e no ranking. */
    private Boolean testProduct;
}
