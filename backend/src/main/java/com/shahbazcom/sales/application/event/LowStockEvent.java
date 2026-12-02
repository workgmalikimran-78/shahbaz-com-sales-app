package com.shahbazcom.sales.application.event;

import java.math.BigDecimal;
import java.util.UUID;

public record LowStockEvent(
        UUID productId,
        String productName,
        String warehouseName,
        BigDecimal quantityOnHand,
        BigDecimal minStockLevel) {}
