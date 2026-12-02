package com.shahbazcom.sales.application.service;

import java.math.BigDecimal;
import java.util.UUID;

public record CreateCustomerCommand(
        String name,
        String contactPerson,
        String mobile,
        String whatsappNumber,
        String email,
        String taxRegistrationNo,
        BigDecimal openingBalance,
        BigDecimal creditLimit,
        int paymentTermsDays,
        UUID assignedSalesmanId) {}
