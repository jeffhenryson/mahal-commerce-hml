package com.cernecommerce.adapter.in.dtos.request;

import io.swagger.v3.oas.annotations.media.Schema;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.util.Set;

/** Configuração do cardápio de sessão (PDV-F021). */
@Data
public class SessionSettingsRequest {

    @Size(max = 30)
    @Schema(example = "VASO_P")
    private String vasoPadraoCodigo;

    @Size(max = 30)
    @Schema(example = "VASO_G")
    private String vasoGrandeCodigo;

    @NotNull
    @DecimalMin("0.00")
    @Digits(integer = 10, fraction = 2)
    @Schema(example = "10.00")
    private BigDecimal upgradeVasoGrandePreco;

    // PDV-F024 — o rosh duplo virou modo sempre disponível (AddSessionRequest.modo = DUPLO). Os dias
    // continuam valendo só para o POST .../rosh avulso, e saem quando o front deixar de usá-lo.
    @Schema(description = "Dias em que o 2º rosh avulso (POST .../rosh) sai de graça. Deprecado: o rosh "
            + "duplo agora é AddSessionRequest.modo = DUPLO, gratuito em qualquer dia.",
            example = "[\"WEDNESDAY\"]", deprecated = true)
    private Set<DayOfWeek> diasDuploRosh;

    @DecimalMin("0.00")
    @Digits(integer = 10, fraction = 2)
    @Schema(description = "Acréscimo do carvão jumbo na sessão. Omitido = mantém o atual.", example = "2.00")
    private BigDecimal upgradeCarvaoJumboPreco;

    @DecimalMin("0.00")
    @Digits(integer = 10, fraction = 2)
    @Schema(description = "PDV-F061 — preço total da sessão com itens pessoais (o narguilé é do cliente). "
            + "Omitido = mantém o atual.", example = "60.00")
    private BigDecimal itensPessoaisPreco;

    @DecimalMin("0.00")
    @Digits(integer = 10, fraction = 2)
    @Schema(description = "PDV-F061 — quanto a sessão com compra de essência sai mais barata que a faixa. "
            + "Omitido = mantém o atual.", example = "5.00")
    private BigDecimal compraEssenciaDesconto;

    @DecimalMin(value = "0.00", inclusive = false)
    @Digits(integer = 10, fraction = 2)
    @Schema(description = "PDV-F062 — preço fechado da sessão \"Promo de essência\" (lata já aberta), "
            + "qualquer que seja a faixa. Omitido = mantém o atual.", example = "10.00")
    private BigDecimal promoEssenciaPreco;

    @DecimalMin("0.00")
    @Digits(integer = 8, fraction = 2)
    @Schema(description = "PDV-F064 — quanto a sessão com a essência que o cliente já comprou sai mais barata "
            + "que a faixa. Omitido = mantém o atual.", example = "5.00")
    private BigDecimal essenciaClienteDesconto;

    @Min(1)
    @Schema(description = "PDV-F064 — dias, contados da conclusão da compra, em que o pacote do cliente vale "
            + "para a sessão. null = sem validade; omitido = mantém o atual.", example = "90", nullable = true)
    private Integer essenciaClienteValidadeDias;

    /** O campo veio no corpo (mesmo nulo): null limpa a validade, ausente mantém a atual. */
    @JsonIgnore
    private boolean essenciaClienteValidadeDiasInformada;

    public void setEssenciaClienteValidadeDias(Integer essenciaClienteValidadeDias) {
        this.essenciaClienteValidadeDias = essenciaClienteValidadeDias;
        this.essenciaClienteValidadeDiasInformada = true;
    }
}
