package com.shahbazcom.sales.presentation.dto.inventory;

import java.math.BigDecimal;
import java.util.UUID;

public record InventoryResponse(
        UUID id,
        UUID productId,
        String productName,
        UUID warehouseId,
        String warehouseName,
        BigDecimal quantityOnHand,
        BigDecimal reservedQuantity,
        BigDecimal availableQuantity) {}
