package com.shahbazcom.sales.application.service;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * The outbox payload written by SalesApplicationService.postSale and read back by
 * OutboxProcessingService - carries everything needed to notify the customer without a second
 * database round-trip to re-fetch the invoice/customer (the outbox processor may run well after
 * the posting transaction, against data that could since have changed).
 */
public record InvoicePostedEventPayload(
        UUID invoiceId,
        String invoiceNumber,
        UUID customerId,
        String customerName,
        String customerEmail,
        String customerWhatsappNumber,
        BigDecimal totalAmount) {}
