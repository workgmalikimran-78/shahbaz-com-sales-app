package com.shahbazcom.sales.presentation.dto.report;

import java.math.BigDecimal;
import java.util.UUID;

public record SalesmanLeaderboardResponse(UUID salesmanId, String salesmanName, BigDecimal totalSales, long saleCount) {}
