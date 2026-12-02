package com.shahbazcom.sales.application.service;

import java.math.BigDecimal;
import java.util.UUID;

public record CreateProductCommand(
        String sku,
        String barcode,
        String name,
        String description,
        UUID categoryId,
        String uom,
        BigDecimal purchasePrice,
        BigDecimal salePrice,
        BigDecimal taxRatePercent,
        BigDecimal minStockLevel) {}
