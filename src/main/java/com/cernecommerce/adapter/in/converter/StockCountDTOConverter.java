package com.cernecommerce.adapter.in.converter;

import com.cernecommerce.adapter.in.dtos.response.StockCountItemResponseDTO;
import com.cernecommerce.adapter.in.dtos.response.StockCountResponseDTO;
import com.cernecommerce.core.domain.model.estoque.StockCount;
import com.cernecommerce.core.domain.model.estoque.StockCountItem;

public class StockCountDTOConverter {

    /**
     * O {@code warehouseCode} vem de fora porque o domínio guarda só o {@code warehouseId} — é o
     * mesmo arranjo de {@code StockMovementDTOConverter.toResponse}.
     */
    public StockCountResponseDTO toResponse(StockCount count, String warehouseCode) {
        StockCountResponseDTO dto = new StockCountResponseDTO();
        dto.setId(count.id());
        dto.setWarehouseCode(warehouseCode);
        dto.setStatus(count.status().name());
        dto.setUsername(count.username());
        dto.setCreatedAt(count.createdAt());
        dto.setClosedAt(count.closedAt());
        dto.setItems(count.items().stream().map(this::toResponse).toList());
        return dto;
    }

    public StockCountItemResponseDTO toResponse(StockCountItem item) {
        StockCountItemResponseDTO dto = new StockCountItemResponseDTO();
        dto.setId(item.id());
        dto.setSku(item.sku());
        dto.setCountedQuantity(item.countedQuantity());
        dto.setExpectedQuantity(item.expectedQuantity());
        dto.setDifference(item.difference());
        dto.setLotCode(item.lotCode());
        return dto;
    }

    /** V225 — acrescenta o cabeçalho da contagem (número, cega, escopo, divisão, pausa, envio). */
    public StockCountResponseDTO comCabecalho(StockCountResponseDTO dto,
            com.cernecommerce.core.domain.model.estoque.contagem.ContagemCega c) {
        if (dto == null || c == null) {
            return dto;
        }
        dto.setStatus(c.status().name());
        dto.setDisplayNumber(c.displayNumber());
        dto.setBlind(c.blind());
        dto.setSnapshotAt(c.snapshotAt());
        dto.setPausedAt(c.pausedAt());
        dto.setSubmittedAt(c.submittedAt());
        dto.setSplit(c.split());
        dto.setScope(new StockCountResponseDTO.Scope(c.scope().categories(), c.scope().brands(),
                c.scope().onlyLastDiff()));
        dto.setAssignments(c.assignments().stream()
                .map(a -> new StockCountResponseDTO.Assignment(a.username(), a.categories())).toList());
        return dto;
    }

    /** V225 — só o cabeçalho (sem itens): o que quem conta recebe. */
    public StockCountResponseDTO doCabecalho(com.cernecommerce.core.domain.model.estoque.contagem.ContagemCega c,
            String warehouseCode) {
        StockCountResponseDTO dto = new StockCountResponseDTO();
        dto.setId(c.id());
        dto.setWarehouseCode(warehouseCode);
        dto.setUsername(c.startedBy());
        dto.setCreatedAt(c.createdAt());
        return comCabecalho(dto, c);
    }
}
