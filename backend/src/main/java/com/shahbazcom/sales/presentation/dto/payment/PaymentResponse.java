package com.shahbazcom.sales.presentation.dto.payment;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record PaymentResponse(
        UUID id,
        String paymentNumber,
        UUID customerId,
        String customerName,
        BigDecimal amount,
        String paymentMethod,
        String status,
        Instant receivedAt,
        UUID receivedById,
        String receivedByName,
        String notes,
        BigDecimal discountAmount,
        UUID relatedPaymentId,
        String relatedPaymentNumber,
        Instant postedAt,
        List<PaymentAllocationResponse> allocations) {}
