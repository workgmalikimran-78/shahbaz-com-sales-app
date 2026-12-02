package com.shahbazcom.sales.domain.repository;

import com.shahbazcom.sales.domain.model.enums.PaymentMethod;
import com.shahbazcom.sales.domain.model.enums.PaymentStatus;
import java.time.Instant;
import java.util.UUID;

/**
 * All fields optional/combinable. paymentNumberPrefix matches the start of paymentNumber (not a
 * substring) - receipt numbers are sequential codes, so prefix is the natural lookup and stays
 * index-backed. from/to bound receivedAt (inclusive).
 */
public record PaymentSearchCriteria(
        UUID customerId,
        PaymentMethod paymentMethod,
        PaymentStatus status,
        UUID receivedByUserId,
        Instant from,
        Instant to,
        String paymentNumberPrefix) {}
