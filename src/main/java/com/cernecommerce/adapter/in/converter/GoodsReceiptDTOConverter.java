package com.cernecommerce.adapter.in.converter;

import com.cernecommerce.adapter.in.dtos.request.GoodsReceiptItemRequest;
import com.cernecommerce.adapter.in.dtos.response.GoodsReceiptItemResponseDTO;
import com.cernecommerce.adapter.in.dtos.response.GoodsReceiptResponseDTO;
import com.cernecommerce.core.domain.model.compras.GoodsReceipt;
import com.cernecommerce.core.domain.model.compras.GoodsReceiptItem;

import java.util.List;

public class GoodsReceiptDTOConverter {

    public List<GoodsReceiptItem> toItems(List<GoodsReceiptItemRequest> requests) {
        return requests.stream()
                .map(r -> new GoodsReceiptItem(r.getSku(), r.getQuantity(), r.getLotCode(), r.getExpiryDate(),
                        r.getUnitCost(), r.getBoxComposition() == null ? null : r.getBoxComposition().toDomain()))
                .toList();
    }

    public GoodsReceiptResponseDTO toResponse(GoodsReceipt receipt) {
        GoodsReceiptResponseDTO dto = new GoodsReceiptResponseDTO();
        dto.setId(receipt.id());
        dto.setSupplierId(receipt.supplierId());
        dto.setWarehouseCode(receipt.warehouseCode());
        dto.setUsername(receipt.username());
        dto.setReceivedAt(receipt.receivedAt());
        dto.setItems(receipt.items().stream().map(this::toResponse).toList());
        return dto;
    }

    private GoodsReceiptItemResponseDTO toResponse(GoodsReceiptItem item) {
        GoodsReceiptItemResponseDTO dto = new GoodsReceiptItemResponseDTO();
        dto.setSku(item.sku());
        dto.setQuantity(item.quantity());
        dto.setLotCode(item.lotCode());
        dto.setExpiryDate(item.expiryDate());
        dto.setUnitCost(item.unitCost());
        return dto;
    }

    /**
     * V224 — as caixas que o recebimento criou, no primeiro item de cada SKU (para as etiquetas). Sem caixas, a
     * resposta fica como era.
     */
    public GoodsReceiptResponseDTO comCaixas(GoodsReceiptResponseDTO dto,
            java.util.List<com.cernecommerce.core.ports.in.CaixaUseCase.CaixaDoRecebimento> caixas) {
        if (dto == null || dto.getItems() == null || caixas == null || caixas.isEmpty()) {
            return dto;
        }
        java.util.Map<String, java.util.List<com.cernecommerce.adapter.in.dtos.response.StockBoxResponses.ReceiptCreated>>
                porSku = new java.util.LinkedHashMap<>();
        for (var c : caixas) {
            porSku.computeIfAbsent(c.sku(), k -> new java.util.ArrayList<>())
                    .add(com.cernecommerce.adapter.in.dtos.response.StockBoxResponses.ReceiptCreated.from(c));
        }
        for (GoodsReceiptItemResponseDTO item : dto.getItems()) {
            var doSku = porSku.remove(item.getSku());
            if (doSku != null) {
                item.setBoxesCreated(doSku);
            }
        }
        return dto;
    }
}
