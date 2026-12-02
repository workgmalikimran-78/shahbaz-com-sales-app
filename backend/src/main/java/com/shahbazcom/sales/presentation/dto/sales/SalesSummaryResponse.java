package com.shahbazcom.sales.presentation.dto.sales;

import java.math.BigDecimal;

public record SalesSummaryResponse(long count, BigDecimal totalAmount) {}
