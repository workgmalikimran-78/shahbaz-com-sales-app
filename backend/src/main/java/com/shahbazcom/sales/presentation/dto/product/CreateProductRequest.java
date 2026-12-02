package com.shahbazcom.sales.presentation.dto.product;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;
import java.util.UUID;

public record CreateProductRequest(
        @NotBlank String sku,
        String barcode,
        @NotBlank String name,
        String description,
        UUID categoryId,
        String uom,
        @PositiveOrZero BigDecimal purchasePrice,
        @PositiveOrZero BigDecimal salePrice,
        @PositiveOrZero BigDecimal taxRatePercent,
        @PositiveOrZero BigDecimal minStockLevel) {}
