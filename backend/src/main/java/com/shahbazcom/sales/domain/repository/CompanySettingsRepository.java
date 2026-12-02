package com.shahbazcom.sales.domain.repository;

import com.shahbazcom.sales.domain.model.CompanySettings;
import java.util.Optional;

public interface CompanySettingsRepository {

    CompanySettings save(CompanySettings companySettings);

    Optional<CompanySettings> findFirstByOrderByCreatedAtAsc();
}
