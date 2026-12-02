package com.shahbazcom.sales.domain.repository;

import com.shahbazcom.sales.domain.model.Warehouse;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WarehouseRepository {

    Warehouse save(Warehouse warehouse);

    Optional<Warehouse> findById(UUID id);

    Optional<Warehouse> findByCode(String code);

    boolean existsByCode(String code);

    List<Warehouse> findAll();

    /** The warehouse a posted sale decrements stock from when none is specified explicitly. */
    Optional<Warehouse> findByDefaultWarehouseTrue();

    /** Used to enforce "at most one default warehouse" when a new one is marked default. */
    List<Warehouse> findAllByDefaultWarehouseTrue();
}
