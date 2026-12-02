package com.shahbazcom.sales.presentation.mapper;

import com.shahbazcom.sales.domain.model.Inventory;
import com.shahbazcom.sales.domain.model.StockMovement;
import com.shahbazcom.sales.presentation.dto.inventory.InventoryResponse;
import com.shahbazcom.sales.presentation.dto.inventory.StockMovementResponse;

public final class InventoryDtoMapper {

    private InventoryDtoMapper() {}

    public static InventoryResponse toResponse(Inventory inventory) {
        return new InventoryResponse(
                inventory.getId(),
                inventory.getProduct().getId(),
                inventory.getProduct().getName(),
                inventory.getWarehouse().getId(),
                inventory.getWarehouse().getName(),
                inventory.getQuantityOnHand(),
                inventory.getReservedQuantity(),
                inventory.availableQuantity());
    }

    public static StockMovementResponse toResponse(StockMovement movement) {
        return new StockMovementResponse(
                movement.getId(),
                movement.getProduct().getId(),
                movement.getWarehouse().getId(),
                movement.getMovementType().name(),
                movement.getQuantity(),
                movement.getReferenceType(),
                movement.getReferenceId(),
                movement.getOccurredAt(),
                movement.getNotes());
    }
}
