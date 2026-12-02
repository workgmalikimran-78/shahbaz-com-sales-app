package com.shahbazcom.sales.presentation.dto.customer;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;
import java.util.UUID;

public record CreateCustomerRequest(
        @NotBlank String name,
        String contactPerson,
        String mobile,
        String whatsappNumber,
        @Email String email,
        String taxRegistrationNo,
        @PositiveOrZero BigDecimal openingBalance,
        @PositiveOrZero BigDecimal creditLimit,
        @PositiveOrZero Integer paymentTermsDays,
        UUID assignedSalesmanId) {}
