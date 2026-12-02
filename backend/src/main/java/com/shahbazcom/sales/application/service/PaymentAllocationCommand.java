package com.shahbazcom.sales.application.service;

import java.math.BigDecimal;
import java.util.UUID;

public record PaymentAllocationCommand(UUID invoiceId, BigDecimal amount) {}
