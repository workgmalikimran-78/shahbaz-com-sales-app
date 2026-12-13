package com.shahbazcom.sales.presentation.dto.sales;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record SaleResponse(
        UUID id,
        String saleNumber,
        UUID customerId,
        String customerName,
        UUID salesmanId,
        String salesmanName,
        String status,
        BigDecimal subtotal,
        BigDecimal discountTotal,
        BigDecimal taxTotal,
        BigDecimal grandTotal,
        String vehicleNo,
        String referenceNo,
        BigDecimal cartageAmount,
        String comments,
        List<SaleItemResponse> items,
        Instant postedAt) {}
