package com.cernecommerce.adapter.in.dtos.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

/** PDV UX parte 4 — vincular ou trocar o cliente do pedido. */
@Data
public class OrderCustomerLinkRequest {

    @NotNull
    @Positive
    @Schema(description = "Cliente que passa a ser o dono do pedido.", example = "123")
    private Long customerId;
}
