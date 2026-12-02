package com.shahbazcom.sales.presentation.dto.report;

import java.math.BigDecimal;
import java.util.UUID;

public record LowStockProductResponse(
        UUID productId,
        String productName,
        UUID warehouseId,
        String warehouseName,
        BigDecimal quantityOnHand,
        BigDecimal minStockLevel) {}
