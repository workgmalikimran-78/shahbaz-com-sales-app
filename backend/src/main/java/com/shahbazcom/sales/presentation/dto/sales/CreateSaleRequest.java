package com.shahbazcom.sales.presentation.dto.sales;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * clientTransactionId/originalCreatedAt exist specifically for Phase 6's offline mobile sync
 * (see docs/OFFLINE_SYNC_DESIGN.md): a sale drafted offline carries the device-generated id
 * and the TRUE transaction time, both preserved through sync rather than replaced by
 * sync-time values - but idempotencyKey (not clientTransactionId) is what the backend
 * actually de-duplicates on, since clientTransactionId has no uniqueness constraint. Mobile
 * sets both to the same value in practice.
 */
public record CreateSaleRequest(
        @NotNull UUID customerId,
        @NotEmpty @Valid List<CreateSaleItemRequest> items,
        UUID idempotencyKey,
        UUID clientTransactionId,
        Instant originalCreatedAt,
        String vehicleNo,
        String referenceNo,
        @PositiveOrZero BigDecimal cartageAmount,
        @Size(max = 1000) String comments) {}
