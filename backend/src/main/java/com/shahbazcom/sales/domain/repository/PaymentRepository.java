package com.shahbazcom.sales.domain.repository;

import com.shahbazcom.sales.domain.model.Payment;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface PaymentRepository extends PaymentRepositoryCustom {

    Payment save(Payment payment);

    Optional<Payment> findById(UUID id);

    Optional<Payment> findByIdempotencyKey(UUID idempotencyKey);

    Page<Payment> findAll(Pageable pageable);
}
