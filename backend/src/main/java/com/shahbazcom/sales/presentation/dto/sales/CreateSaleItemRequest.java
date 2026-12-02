package com.shahbazcom.sales.presentation.dto.sales;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;
import java.util.UUID;

public record CreateSaleItemRequest(
        @NotNull UUID productId,
        @NotNull @DecimalMin(value = "0.0001") BigDecimal quantity,
        @PositiveOrZero BigDecimal discountAmount) {}
