package com.shahbazcom.sales.presentation.dto.warehouse;

import java.util.UUID;

public record WarehouseResponse(
        UUID id, String code, String name, String address, boolean defaultWarehouse, String status) {}
