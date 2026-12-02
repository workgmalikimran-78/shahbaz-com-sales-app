package com.shahbazcom.sales.domain.repository;

import com.shahbazcom.sales.domain.model.enums.InvoiceStatus;
import java.time.Instant;
import java.util.UUID;

/**
 * All fields optional/combinable. salesmanId joins through sale.salesman (invoices have no
 * salesman column of their own). outstandingOnly restricts to ISSUED/PARTIALLY_PAID. from/to
 * bound createdAt. invoiceNumberPrefix matches the start of invoiceNumber.
 */
public record InvoiceSearchCriteria(
        UUID customerId,
        UUID salesmanId,
        InvoiceStatus status,
        Boolean outstandingOnly,
        Instant from,
        Instant to,
        String invoiceNumberPrefix) {}
