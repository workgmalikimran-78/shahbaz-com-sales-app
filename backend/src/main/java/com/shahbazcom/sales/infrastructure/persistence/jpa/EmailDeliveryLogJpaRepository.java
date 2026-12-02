package com.shahbazcom.sales.infrastructure.persistence.jpa;

import com.shahbazcom.sales.domain.model.EmailDeliveryLog;
import com.shahbazcom.sales.domain.repository.EmailDeliveryLogRepository;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EmailDeliveryLogJpaRepository
        extends JpaRepository<EmailDeliveryLog, UUID>, EmailDeliveryLogRepository {}
