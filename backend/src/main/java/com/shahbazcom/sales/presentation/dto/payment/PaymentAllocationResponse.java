package com.shahbazcom.sales.presentation.dto.payment;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record PaymentAllocationResponse(
        UUID invoiceId,
        String invoiceNumber,
        BigDecimal allocatedAmount,
        String instrumentType,
        String chequeNumber,
        String bankName,
        LocalDate clearingDate) {}
