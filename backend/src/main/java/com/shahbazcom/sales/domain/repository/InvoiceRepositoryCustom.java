package com.shahbazcom.sales.domain.repository;

import com.shahbazcom.sales.domain.model.Invoice;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface InvoiceRepositoryCustom {

    Page<Invoice> search(InvoiceSearchCriteria criteria, Pageable pageable);
}
