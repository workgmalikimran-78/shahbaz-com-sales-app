package com.shahbazcom.sales.infrastructure.persistence.jpa;

import com.shahbazcom.sales.domain.model.PasswordResetToken;
import com.shahbazcom.sales.domain.repository.PasswordResetTokenRepository;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PasswordResetTokenJpaRepository
        extends JpaRepository<PasswordResetToken, UUID>, PasswordResetTokenRepository {}
