package com.shahbazcom.sales.presentation.dto.report;

import java.math.BigDecimal;
import java.util.UUID;

public record TopProductResponse(UUID productId, String productName, BigDecimal quantitySold, BigDecimal revenue) {}
