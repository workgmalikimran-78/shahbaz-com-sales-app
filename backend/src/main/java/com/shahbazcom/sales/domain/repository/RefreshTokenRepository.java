package com.shahbazcom.sales.domain.repository;

import com.shahbazcom.sales.domain.model.RefreshToken;
import java.util.Optional;

public interface RefreshTokenRepository {

    RefreshToken save(RefreshToken refreshToken);

    Optional<RefreshToken> findByTokenHash(String tokenHash);
}
