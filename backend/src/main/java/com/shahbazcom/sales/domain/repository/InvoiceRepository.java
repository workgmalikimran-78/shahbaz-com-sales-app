package com.shahbazcom.sales.domain.repository;

import com.shahbazcom.sales.domain.model.Invoice;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface InvoiceRepository {

    Invoice save(Invoice invoice);

    Optional<Invoice> findById(UUID id);

    Optional<Invoice> findBySaleId(UUID saleId);

    Page<Invoice> findAll(Pageable pageable);
}
