package com.shahbazcom.sales.presentation.mapper;

import com.shahbazcom.sales.domain.model.Warehouse;
import com.shahbazcom.sales.presentation.dto.warehouse.WarehouseResponse;

public final class WarehouseDtoMapper {

    private WarehouseDtoMapper() {}

    public static WarehouseResponse toResponse(Warehouse warehouse) {
        return new WarehouseResponse(
                warehouse.getId(),
                warehouse.getCode(),
                warehouse.getName(),
                warehouse.getAddress(),
                warehouse.isDefaultWarehouse(),
                warehouse.getStatus().name());
    }
}
