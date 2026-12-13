package com.shahbazcom.sales.domain.repository;

import com.shahbazcom.sales.domain.model.Sale;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface SaleRepository {

    Sale save(Sale sale);

    Optional<Sale> findById(UUID id);

    Optional<Sale> findByIdempotencyKey(UUID idempotencyKey);

    Page<Sale> findAll(Pageable pageable);

    void deleteById(UUID id);
}
