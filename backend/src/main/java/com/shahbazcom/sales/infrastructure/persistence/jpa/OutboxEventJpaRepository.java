package com.shahbazcom.sales.infrastructure.persistence.jpa;

import com.shahbazcom.sales.domain.model.OutboxEvent;
import com.shahbazcom.sales.domain.repository.OutboxEventRepository;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OutboxEventJpaRepository extends JpaRepository<OutboxEvent, UUID>, OutboxEventRepository {}
