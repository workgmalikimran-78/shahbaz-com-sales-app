package com.shahbazcom.sales.domain.repository;

import com.shahbazcom.sales.domain.model.Customer;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface CustomerRepositoryCustom {

    Page<Customer> search(CustomerSearchCriteria criteria, Pageable pageable);
}
