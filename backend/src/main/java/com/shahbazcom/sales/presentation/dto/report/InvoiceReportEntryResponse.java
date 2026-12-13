package com.shahbazcom.sales.presentation.dto.report;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record InvoiceReportEntryResponse(
        UUID saleId,
        String invoiceNumber,
        Instant postedAt,
        UUID customerId,
        String customerName,
        String customerCode,
        UUID salesmanId,
        String salesmanName,
        String vehicleNo,
        List<InvoiceReportLineItemResponse> items,
        BigDecimal quantityTotal,
        BigDecimal grandTotal,
        BigDecimal discountTotal,
        BigDecimal cashTotal,
        BigDecimal chequeTotal,
        String paymentNumbers,
        String chequeNumbers,
        String bankNames,
        LocalDate chequeClearingDate,
        String remarks) {}
