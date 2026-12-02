package com.shahbazcom.sales.infrastructure.persistence.jpa;

import com.shahbazcom.sales.domain.model.PrintLog;
import com.shahbazcom.sales.domain.repository.PrintLogRepository;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PrintLogJpaRepository extends JpaRepository<PrintLog, UUID>, PrintLogRepository {}
