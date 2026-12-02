package com.shahbazcom.sales.infrastructure.persistence.jpa;

import com.shahbazcom.sales.domain.model.Invoice;
import com.shahbazcom.sales.domain.repository.InvoiceRepository;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InvoiceJpaRepository extends JpaRepository<Invoice, UUID>, InvoiceRepository {}
