package com.shahbazcom.sales.domain.repository;

import com.shahbazcom.sales.domain.model.CustomerAddress;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CustomerAddressRepository {

    CustomerAddress save(CustomerAddress address);

    Optional<CustomerAddress> findById(UUID id);

    List<CustomerAddress> findAllByCustomerId(UUID customerId);

    void delete(CustomerAddress address);
}
