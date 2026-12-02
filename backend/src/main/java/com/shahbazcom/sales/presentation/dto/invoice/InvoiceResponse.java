package com.shahbazcom.sales.presentation.dto.invoice;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record InvoiceResponse(
        UUID id,
        String invoiceNumber,
        UUID saleId,
        String saleNumber,
        UUID customerId,
        String customerName,
        String status,
        BigDecimal totalAmount,
        BigDecimal amountPaid,
        BigDecimal balanceDue,
        LocalDate dueDate) {}
