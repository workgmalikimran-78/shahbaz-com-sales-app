package com.shahbazcom.sales.presentation.dto.inventory;

import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.UUID;

public record StockAdjustmentRequest(
        @NotNull UUID productId,
        @NotNull UUID warehouseId,
        @NotNull BigDecimal delta,
        String notes,
        boolean allowNegative) {}
