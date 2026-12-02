package com.shahbazcom.sales.presentation.dto.report;

import java.math.BigDecimal;
import java.util.UUID;

public record TopCustomerResponse(UUID customerId, String customerName, BigDecimal totalPurchased) {}
