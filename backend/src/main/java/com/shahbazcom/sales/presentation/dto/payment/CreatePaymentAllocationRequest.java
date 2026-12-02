package com.shahbazcom.sales.presentation.dto.payment;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.UUID;

public record CreatePaymentAllocationRequest(
        @NotNull UUID invoiceId, @NotNull @DecimalMin(value = "0.0001") BigDecimal amount) {}
