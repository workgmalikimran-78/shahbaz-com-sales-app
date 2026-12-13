package com.shahbazcom.sales.presentation.dto.report;

import java.math.BigDecimal;
import java.util.List;

public record InvoiceReportResponse(
        List<InvoiceReportEntryResponse> entries,
        List<InvoiceReportCategorySummaryResponse> categorySummary,
        BigDecimal grandAmountTotal,
        BigDecimal grandDiscountTotal,
        BigDecimal grandCashTotal,
        BigDecimal grandChequeTotal) {}
