package com.shahbazcom.sales.presentation.dto.report;

import java.math.BigDecimal;

public record InvoiceReportLineItemResponse(
        String sku,
        String productName,
        String categoryName,
        BigDecimal quantity,
        BigDecimal unitPrice,
        BigDecimal lineTotal) {}
