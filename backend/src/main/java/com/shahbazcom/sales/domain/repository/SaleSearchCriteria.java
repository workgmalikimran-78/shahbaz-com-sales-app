package com.shahbazcom.sales.domain.repository;

import com.shahbazcom.sales.domain.model.enums.SaleStatus;
import java.time.Instant;
import java.util.UUID;

/** All fields optional/combinable. saleNumberPrefix matches the start of saleNumber. from/to bound createdAt. */
public record SaleSearchCriteria(
        UUID salesmanId, SaleStatus status, Instant from, Instant to, String saleNumberPrefix) {}
