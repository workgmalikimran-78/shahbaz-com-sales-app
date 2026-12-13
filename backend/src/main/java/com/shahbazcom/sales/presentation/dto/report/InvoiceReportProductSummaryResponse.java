package com.shahbazcom.sales.presentation.dto.report;

import java.math.BigDecimal;

public record InvoiceReportProductSummaryResponse(String productName, BigDecimal quantityTotal) {}
