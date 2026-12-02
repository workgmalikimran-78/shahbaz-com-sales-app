package com.shahbazcom.sales.presentation.dto.customer;

import java.math.BigDecimal;
import java.util.UUID;

public record CustomerResponse(
        UUID id,
        String customerCode,
        String name,
        String contactPerson,
        String mobile,
        String whatsappNumber,
        String email,
        String taxRegistrationNo,
        BigDecimal openingBalance,
        BigDecimal creditLimit,
        int paymentTermsDays,
        UUID assignedSalesmanId,
        String assignedSalesmanName,
        BigDecimal outstandingBalance,
        String status) {}
