package com.shahbazcom.sales.infrastructure.persistence.jpa;

import com.shahbazcom.sales.domain.model.CustomerAddress;
import com.shahbazcom.sales.domain.repository.CustomerAddressRepository;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CustomerAddressJpaRepository
        extends JpaRepository<CustomerAddress, UUID>, CustomerAddressRepository {}
