package com.shahbazcom.sales.presentation.dto.report;

import java.math.BigDecimal;
import java.time.LocalDate;

public record DailySalesPoint(LocalDate date, BigDecimal total) {}
