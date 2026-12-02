package com.shahbazcom.sales.presentation.dto.report;

import java.math.BigDecimal;

public record PaymentCollectionSummaryResponse(BigDecimal totalCollected, long paymentCount) {}
