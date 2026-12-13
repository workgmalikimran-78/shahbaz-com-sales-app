package com.shahbazcom.sales.presentation.dto.payment;

import com.shahbazcom.sales.domain.model.enums.PaymentMethod;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record CreatePaymentRequest(
        @NotNull UUID customerId,
        @NotNull @DecimalMin(value = "0.0001") BigDecimal amount,
        @NotNull PaymentMethod paymentMethod,
        UUID idempotencyKey,
        @Size(max = 500) String notes,
        @PositiveOrZero BigDecimal discountAmount,
        UUID relatedPaymentId,
        Instant receivedAt,
        @Valid List<CreatePaymentAllocationRequest> allocations) {}
