package com.shahbazcom.sales.infrastructure.persistence.jpa;

import com.shahbazcom.sales.domain.model.MessageDeliveryLog;
import com.shahbazcom.sales.domain.repository.MessageDeliveryLogRepository;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MessageDeliveryLogJpaRepository
        extends JpaRepository<MessageDeliveryLog, UUID>, MessageDeliveryLogRepository {}
