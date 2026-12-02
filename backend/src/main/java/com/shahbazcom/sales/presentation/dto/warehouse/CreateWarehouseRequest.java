package com.shahbazcom.sales.presentation.dto.warehouse;

import jakarta.validation.constraints.NotBlank;

public record CreateWarehouseRequest(
        @NotBlank String code, @NotBlank String name, String address, boolean defaultWarehouse) {}
