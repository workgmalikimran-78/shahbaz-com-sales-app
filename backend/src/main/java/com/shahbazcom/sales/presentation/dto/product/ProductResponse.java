package com.shahbazcom.sales.presentation.dto.product;

import java.math.BigDecimal;
import java.util.UUID;

public record ProductResponse(
        UUID id,
        String sku,
        String barcode,
        String name,
        String description,
        UUID categoryId,
        String categoryName,
        String uom,
        BigDecimal purchasePrice,
        BigDecimal salePrice,
        BigDecimal taxRatePercent,
        BigDecimal minStockLevel,
        String status) {}
