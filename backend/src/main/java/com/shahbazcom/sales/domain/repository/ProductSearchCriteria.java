package com.shahbazcom.sales.domain.repository;

import java.util.UUID;

/**
 * search matches name/sku/barcode (substring, case-insensitive). categoryId restricts to one
 * category. inStockOnly, when true, restricts to products with available quantity (on hand minus
 * reserved) greater than zero in at least one warehouse.
 */
public record ProductSearchCriteria(String search, UUID categoryId, Boolean inStockOnly) {}
