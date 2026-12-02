package com.shahbazcom.sales.presentation.dto.inventory;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record StockMovementResponse(
        UUID id,
        UUID productId,
        UUID warehouseId,
        String movementType,
        BigDecimal quantity,
        String referenceType,
        UUID referenceId,
        Instant occurredAt,
        String notes) {}
