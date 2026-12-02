package com.shahbazcom.sales.presentation.dto.product;

import jakarta.validation.constraints.NotBlank;
import java.util.UUID;

public record CreateProductCategoryRequest(@NotBlank String name, UUID parentCategoryId) {}
