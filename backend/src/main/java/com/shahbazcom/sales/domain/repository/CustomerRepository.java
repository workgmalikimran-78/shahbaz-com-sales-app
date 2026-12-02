package com.shahbazcom.sales.domain.repository;

import com.shahbazcom.sales.domain.model.Customer;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface CustomerRepository extends CustomerRepositoryCustom {

    Customer save(Customer customer);

    Optional<Customer> findById(UUID id);

    Optional<Customer> findByCustomerCode(String customerCode);

    boolean existsByCustomerCode(String customerCode);

    Page<Customer> findAll(Pageable pageable);
}
