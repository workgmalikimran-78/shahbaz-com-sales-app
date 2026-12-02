package com.shahbazcom.sales.presentation.dto.product;

import java.util.UUID;

public record ProductCategoryResponse(UUID id, String name, UUID parentCategoryId) {}
