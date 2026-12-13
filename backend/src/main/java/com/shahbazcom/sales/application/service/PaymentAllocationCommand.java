package com.shahbazcom.sales.application.service;

import com.shahbazcom.sales.domain.model.enums.PaymentInstrumentType;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record PaymentAllocationCommand(
        UUID invoiceId,
        BigDecimal amount,
        PaymentInstrumentType instrumentType,
        String chequeNumber,
        String bankName,
        LocalDate clearingDate) {}
