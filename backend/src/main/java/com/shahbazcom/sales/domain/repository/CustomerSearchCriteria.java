package com.shahbazcom.sales.domain.repository;

/**
 * search matches name/customerCode/mobile (substring, case-insensitive). hasOutstandingBalance,
 * when true, restricts to customers with outstandingBalance > 0; null/false means no restriction.
 */
public record CustomerSearchCriteria(String search, Boolean hasOutstandingBalance) {}
