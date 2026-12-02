package com.shahbazcom.sales.domain.repository;

import com.shahbazcom.sales.domain.model.CustomerLedger;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface CustomerLedgerRepository {

    CustomerLedger save(CustomerLedger entry);

    Page<CustomerLedger> findAllByCustomerIdOrderByEntryDateDesc(UUID customerId, Pageable pageable);
}
