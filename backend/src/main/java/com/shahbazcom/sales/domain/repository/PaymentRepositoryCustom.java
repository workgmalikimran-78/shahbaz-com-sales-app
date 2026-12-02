package com.shahbazcom.sales.domain.repository;

import com.shahbazcom.sales.domain.model.Payment;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface PaymentRepositoryCustom {

    Page<Payment> search(PaymentSearchCriteria criteria, Pageable pageable);
}
