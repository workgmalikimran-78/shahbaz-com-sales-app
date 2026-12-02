package com.shahbazcom.sales.application.service;

import com.shahbazcom.sales.application.exception.DuplicateResourceException;
import com.shahbazcom.sales.application.exception.ResourceNotFoundException;
import com.shahbazcom.sales.domain.model.Warehouse;
import com.shahbazcom.sales.domain.model.enums.WarehouseStatus;
import com.shahbazcom.sales.domain.repository.WarehouseRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WarehouseApplicationService {

    private final WarehouseRepository warehouseRepository;

    public WarehouseApplicationService(WarehouseRepository warehouseRepository) {
        this.warehouseRepository = warehouseRepository;
    }

    @Transactional
    public Warehouse create(String code, String name, String address, boolean defaultWarehouse) {
        if (warehouseRepository.existsByCode(code)) {
            throw new DuplicateResourceException("A warehouse with code '" + code + "' already exists.");
        }
        if (defaultWarehouse) {
            clearExistingDefault(null);
        }
        Warehouse warehouse = new Warehouse();
        warehouse.setCode(code);
        warehouse.setName(name);
        warehouse.setAddress(address);
        warehouse.setDefaultWarehouse(defaultWarehouse);
        return warehouseRepository.save(warehouse);
    }

    @Transactional
    public Warehouse update(UUID id, String name, String address, boolean defaultWarehouse) {
        Warehouse warehouse = getById(id);
        if (defaultWarehouse) {
            clearExistingDefault(id);
        }
        warehouse.setName(name);
        warehouse.setAddress(address);
        warehouse.setDefaultWarehouse(defaultWarehouse);
        return warehouseRepository.save(warehouse);
    }

    // SalesApplicationService.postSale relies on exactly one default warehouse existing
    // (findByDefaultWarehouseTrue) - without this, marking a second warehouse as default would
    // leave two, and that lookup throws on a non-unique result the next time a sale is posted.
    private void clearExistingDefault(UUID excludeId) {
        for (Warehouse existing : warehouseRepository.findAllByDefaultWarehouseTrue()) {
            if (!existing.getId().equals(excludeId)) {
                existing.setDefaultWarehouse(false);
                warehouseRepository.save(existing);
            }
        }
    }

    public Warehouse getById(UUID id) {
        return warehouseRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("warehouse", id));
    }

    public List<Warehouse> listAll() {
        return warehouseRepository.findAll();
    }

    @Transactional
    public Warehouse deactivate(UUID id) {
        Warehouse warehouse = getById(id);
        warehouse.setStatus(WarehouseStatus.INACTIVE);
        return warehouseRepository.save(warehouse);
    }

    @Transactional
    public Warehouse activate(UUID id) {
        Warehouse warehouse = getById(id);
        warehouse.setStatus(WarehouseStatus.ACTIVE);
        return warehouseRepository.save(warehouse);
    }
}
