package com.shahbazcom.sales.application.service;

import com.shahbazcom.sales.domain.model.enums.PaymentMethod;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record CreatePaymentCommand(
        UUID customerId,
        BigDecimal amount,
        PaymentMethod paymentMethod,
        UUID receivedByUserId,
        UUID idempotencyKey,
        String notes,
        BigDecimal discountAmount,
        UUID relatedPaymentId,
        Instant receivedAt,
        List<PaymentAllocationCommand> allocations) {}
