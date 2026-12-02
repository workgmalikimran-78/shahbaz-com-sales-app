package com.shahbazcom.sales.infrastructure.persistence.jpa;

import com.shahbazcom.sales.domain.model.Notification;
import com.shahbazcom.sales.domain.repository.NotificationRepository;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationJpaRepository extends JpaRepository<Notification, UUID>, NotificationRepository {}
