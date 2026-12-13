package com.shahbazcom.sales.presentation.dto.payment;

import com.shahbazcom.sales.domain.model.enums.PaymentInstrumentType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record CreatePaymentAllocationRequest(
        @NotNull UUID invoiceId,
        @NotNull @DecimalMin(value = "0.0001") BigDecimal amount,
        @NotNull PaymentInstrumentType instrumentType,
        @Size(max = 50) String chequeNumber,
        @Size(max = 100) String bankName,
        LocalDate clearingDate) {}
