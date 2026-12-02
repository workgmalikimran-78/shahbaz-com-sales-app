package com.shahbazcom.sales.infrastructure.persistence.jpa;

import com.shahbazcom.sales.domain.model.CompanySettings;
import com.shahbazcom.sales.domain.repository.CompanySettingsRepository;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CompanySettingsJpaRepository
        extends JpaRepository<CompanySettings, UUID>, CompanySettingsRepository {}
