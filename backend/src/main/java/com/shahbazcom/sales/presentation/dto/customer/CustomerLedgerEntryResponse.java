package com.shahbazcom.sales.presentation.dto.customer;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record CustomerLedgerEntryResponse(
        UUID id,
        String entryType,
        BigDecimal amount,
        BigDecimal runningBalance,
        String referenceType,
        UUID referenceId,
        String description,
        Instant entryDate) {}
