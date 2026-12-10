package com.cernecommerce.adapter.in.dtos.response;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class GoodsReceiptItemResponseDTO {
    private String sku;
    private BigDecimal quantity;
    private String lotCode;
    private LocalDate expiryDate;
    private BigDecimal unitCost;
    /** V224 — caixas criadas para este SKU no recebimento, para as etiquetas. Nulo sem caixas. */
    private java.util.List<StockBoxResponses.ReceiptCreated> boxesCreated;
}
