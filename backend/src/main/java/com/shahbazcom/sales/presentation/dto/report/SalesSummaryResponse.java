package com.shahbazcom.sales.presentation.dto.report;

import java.math.BigDecimal;

public record SalesSummaryResponse(
        BigDecimal totalSales, long saleCount, BigDecimal totalTax, BigDecimal totalDiscount) {}
