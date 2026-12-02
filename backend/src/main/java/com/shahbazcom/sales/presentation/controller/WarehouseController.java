package com.shahbazcom.sales.presentation.controller;

import com.shahbazcom.sales.application.service.WarehouseApplicationService;
import com.shahbazcom.sales.domain.model.Warehouse;
import com.shahbazcom.sales.presentation.dto.warehouse.CreateWarehouseRequest;
import com.shahbazcom.sales.presentation.dto.warehouse.UpdateWarehouseRequest;
import com.shahbazcom.sales.presentation.dto.warehouse.WarehouseResponse;
import com.shahbazcom.sales.presentation.mapper.WarehouseDtoMapper;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/warehouses")
public class WarehouseController {

    private final WarehouseApplicationService warehouseApplicationService;

    public WarehouseController(WarehouseApplicationService warehouseApplicationService) {
        this.warehouseApplicationService = warehouseApplicationService;
    }

    @PostMapping
    @PreAuthorize("hasAuthority('WAREHOUSE:CREATE')")
    @ResponseStatus(HttpStatus.CREATED)
    public WarehouseResponse create(@Valid @RequestBody CreateWarehouseRequest request) {
        Warehouse warehouse = warehouseApplicationService.create(
                request.code(), request.name(), request.address(), request.defaultWarehouse());
        return WarehouseDtoMapper.toResponse(warehouse);
    }

    @GetMapping
    @PreAuthorize("hasAuthority('WAREHOUSE:READ')")
    public List<WarehouseResponse> listAll() {
        return warehouseApplicationService.listAll().stream().map(WarehouseDtoMapper::toResponse).toList();
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('WAREHOUSE:READ')")
    public WarehouseResponse getById(@PathVariable UUID id) {
        return WarehouseDtoMapper.toResponse(warehouseApplicationService.getById(id));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('WAREHOUSE:UPDATE')")
    public WarehouseResponse update(@PathVariable UUID id, @Valid @RequestBody UpdateWarehouseRequest request) {
        Warehouse warehouse = warehouseApplicationService.update(
                id, request.name(), request.address(), request.defaultWarehouse());
        return WarehouseDtoMapper.toResponse(warehouse);
    }

    @PostMapping("/{id}/deactivate")
    @PreAuthorize("hasAuthority('WAREHOUSE:UPDATE')")
    public WarehouseResponse deactivate(@PathVariable UUID id) {
        return WarehouseDtoMapper.toResponse(warehouseApplicationService.deactivate(id));
    }

    @PostMapping("/{id}/activate")
    @PreAuthorize("hasAuthority('WAREHOUSE:UPDATE')")
    public WarehouseResponse activate(@PathVariable UUID id) {
        return WarehouseDtoMapper.toResponse(warehouseApplicationService.activate(id));
    }
}
