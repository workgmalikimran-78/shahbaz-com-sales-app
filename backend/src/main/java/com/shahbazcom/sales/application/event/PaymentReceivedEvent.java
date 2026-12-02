package com.shahbazcom.sales.application.event;

import java.math.BigDecimal;
import java.util.UUID;

public record PaymentReceivedEvent(
        UUID paymentId, String paymentNumber, String customerName, BigDecimal amount) {}
