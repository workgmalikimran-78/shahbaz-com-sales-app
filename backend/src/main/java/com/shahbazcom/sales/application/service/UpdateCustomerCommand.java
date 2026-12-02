package com.shahbazcom.sales.application.service;

import java.math.BigDecimal;
import java.util.UUID;

public record UpdateCustomerCommand(
        String name,
        String contactPerson,
        String mobile,
        String whatsappNumber,
        String email,
        String taxRegistrationNo,
        BigDecimal creditLimit,
        int paymentTermsDays,
        UUID assignedSalesmanId) {}
