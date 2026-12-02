package com.shahbazcom.sales.infrastructure.persistence.jpa;

import com.shahbazcom.sales.domain.model.RefreshToken;
import com.shahbazcom.sales.domain.repository.RefreshTokenRepository;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RefreshTokenJpaRepository
        extends JpaRepository<RefreshToken, UUID>, RefreshTokenRepository {}
