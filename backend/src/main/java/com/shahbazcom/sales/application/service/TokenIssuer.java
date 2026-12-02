package com.shahbazcom.sales.application.service;

import com.shahbazcom.sales.domain.model.RefreshToken;
import com.shahbazcom.sales.domain.model.User;
import com.shahbazcom.sales.domain.repository.RefreshTokenRepository;
import com.shahbazcom.sales.infrastructure.security.JwtTokenProvider;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Shared by login and refresh-token rotation - both need to mint a fresh access+refresh pair. */
@Component
public class TokenIssuer {

    private final RefreshTokenRepository refreshTokenRepository;
    private final JwtTokenProvider jwtTokenProvider;

    public TokenIssuer(RefreshTokenRepository refreshTokenRepository, JwtTokenProvider jwtTokenProvider) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.jwtTokenProvider = jwtTokenProvider;
    }

    /** Mints and persists a new access+refresh pair for the user. Returns the pair plus the new refresh token's id. */
    public IssuedTokens issueTokenPair(User user) {
        String accessToken = jwtTokenProvider.generateAccessToken(user);
        String rawRefreshToken = jwtTokenProvider.generateOpaqueRefreshToken();

        RefreshToken refreshToken = new RefreshToken();
        refreshToken.setUser(user);
        refreshToken.setTokenHash(jwtTokenProvider.hashToken(rawRefreshToken));
        refreshToken.setIssuedAt(Instant.now());
        refreshToken.setExpiresAt(Instant.now().plus(jwtTokenProvider.getRefreshTokenTtl()));
        RefreshToken saved = refreshTokenRepository.save(refreshToken);

        return new IssuedTokens(new TokenPair(accessToken, rawRefreshToken), saved.getId());
    }

    public record IssuedTokens(TokenPair tokenPair, UUID refreshTokenId) {}
}
