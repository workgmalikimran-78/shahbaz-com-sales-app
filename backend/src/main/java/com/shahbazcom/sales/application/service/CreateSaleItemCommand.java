package com.shahbazcom.sales.application.service;

import java.math.BigDecimal;
import java.util.UUID;

public record CreateSaleItemCommand(UUID productId, BigDecimal quantity, BigDecimal discountAmount) {}
