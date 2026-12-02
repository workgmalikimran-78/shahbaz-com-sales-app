package com.shahbazcom.sales.domain.repository;

import com.shahbazcom.sales.domain.model.OutboxEvent;
import com.shahbazcom.sales.domain.model.enums.OutboxEventStatus;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Pageable;

public interface OutboxEventRepository {

    OutboxEvent save(OutboxEvent event);

    List<OutboxEvent> findByStatusOrderByCreatedAtAsc(OutboxEventStatus status, Pageable pageable);

    java.util.Optional<OutboxEvent> findById(UUID id);
}
