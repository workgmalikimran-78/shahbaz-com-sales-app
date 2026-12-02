package com.shahbazcom.sales.presentation.dto.report;

import java.math.BigDecimal;

public record ReceivablesAgingResponse(
        BigDecimal totalOutstanding,
        BigDecimal current,
        BigDecimal overdue1To30Days,
        BigDecimal overdue31To60Days,
        BigDecimal overdue61PlusDays) {}
