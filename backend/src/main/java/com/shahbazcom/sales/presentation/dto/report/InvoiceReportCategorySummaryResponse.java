package com.shahbazcom.sales.presentation.dto.report;

import java.math.BigDecimal;
import java.util.List;

public record InvoiceReportCategorySummaryResponse(
        String categoryName, BigDecimal quantityTotal, List<InvoiceReportProductSummaryResponse> products) {}
