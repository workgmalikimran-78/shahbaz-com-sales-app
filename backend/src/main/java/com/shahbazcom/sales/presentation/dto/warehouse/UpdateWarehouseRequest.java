package com.shahbazcom.sales.presentation.dto.warehouse;

import jakarta.validation.constraints.NotBlank;

public record UpdateWarehouseRequest(@NotBlank String name, String address, boolean defaultWarehouse) {}
