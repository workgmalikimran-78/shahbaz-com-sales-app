package com.shahbazcom.sales.domain.repository;

import java.math.BigDecimal;

/** Aggregate count/total of POSTED sales matching a summary query - never partial/page-limited. */
public record SalesSummary(long count, BigDecimal totalAmount) {}
