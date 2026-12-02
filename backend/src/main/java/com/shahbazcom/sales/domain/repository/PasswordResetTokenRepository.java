package com.shahbazcom.sales.domain.repository;

import com.shahbazcom.sales.domain.model.PasswordResetToken;
import java.util.Optional;

public interface PasswordResetTokenRepository {

    PasswordResetToken save(PasswordResetToken token);

    Optional<PasswordResetToken> findByTokenHash(String tokenHash);
}
