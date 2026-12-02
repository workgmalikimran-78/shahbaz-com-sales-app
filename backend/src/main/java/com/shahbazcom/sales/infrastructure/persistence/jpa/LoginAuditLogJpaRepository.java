package com.shahbazcom.sales.infrastructure.persistence.jpa;

import com.shahbazcom.sales.domain.model.LoginAuditLog;
import com.shahbazcom.sales.domain.repository.LoginAuditLogRepository;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LoginAuditLogJpaRepository
        extends JpaRepository<LoginAuditLog, UUID>, LoginAuditLogRepository {}
