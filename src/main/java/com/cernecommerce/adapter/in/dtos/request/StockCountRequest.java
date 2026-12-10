package com.cernecommerce.adapter.in.dtos.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** Abertura de um balanço de inventário (EST-F006). */
@Data
public class StockCountRequest {

    @NotBlank
    @Size(min = 2, max = 50)
    private String warehouseCode;

    /**
     * V225 — {@code true} = contagem cega (front novo, permissão de leitura de produto). Ausente/false = o balanço de
     * antes, que exige {@code ESTOQUE_STOCK_MANAGE} e fecha com {@code /close}.
     */
    private Boolean blind;

    /** V225 — escopo da contagem cega; ausente = todos os produtos contáveis. */
    @jakarta.validation.Valid
    private ScopeRequest scope;

    /** V225 — "Dividir entre pessoas": cada uma assume categorias por {@code POST /{id}/assignments}. */
    private Boolean split;

    public record ScopeRequest(@Size(max = 200) java.util.List<Long> categories,
            @Size(max = 200) java.util.List<Long> brands, Boolean onlyLastDiff) {

        public com.cernecommerce.core.domain.model.estoque.contagem.EscopoContagem toDomain() {
            return new com.cernecommerce.core.domain.model.estoque.contagem.EscopoContagem(categories, brands,
                    Boolean.TRUE.equals(onlyLastDiff));
        }
    }
}
