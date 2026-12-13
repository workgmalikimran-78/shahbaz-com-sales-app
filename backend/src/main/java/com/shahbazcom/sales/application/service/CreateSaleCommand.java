package com.shahbazcom.sales.application.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record CreateSaleCommand(
        UUID customerId,
        UUID salesmanId,
        List<CreateSaleItemCommand> items,
        UUID idempotencyKey,
        UUID clientTransactionId,
        Instant originalCreatedAt,
        String vehicleNo,
        String referenceNo,
        BigDecimal cartageAmount,
        String comments) {}
