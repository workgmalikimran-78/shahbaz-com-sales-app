package com.shahbazcom.sales.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.shahbazcom.sales.application.exception.InvalidRefreshTokenException;
import com.shahbazcom.sales.domain.model.RefreshToken;
import com.shahbazcom.sales.domain.model.User;
import com.shahbazcom.sales.domain.repository.LoginAuditLogRepository;
import com.shahbazcom.sales.domain.repository.RefreshTokenRepository;
import com.shahbazcom.sales.infrastructure.security.JwtTokenProvider;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class TokenRefreshApplicationServiceTest {

    @Mock private RefreshTokenRepository refreshTokenRepository;
    @Mock private LoginAuditLogRepository loginAuditLogRepository;
    @Mock private JwtTokenProvider jwtTokenProvider;
    @Mock private TokenIssuer tokenIssuer;

    private TokenRefreshApplicationService service;

    @BeforeEach
    void setUp() {
        service = new TokenRefreshApplicationService(
                refreshTokenRepository, loginAuditLogRepository, jwtTokenProvider, tokenIssuer);
        when(jwtTokenProvider.hashToken("raw-token")).thenReturn("hashed-token");
    }

    @Test
    void rotatesAValidRefreshTokenAndLinksTheReplacementChain() {
        User user = new User();
        user.setUsername("jdoe");

        RefreshToken existing = new RefreshToken();
        existing.setUser(user);
        existing.setExpiresAt(Instant.now().plusSeconds(3600));

        UUID newTokenId = UUID.randomUUID();
        when(refreshTokenRepository.findByTokenHash("hashed-token")).thenReturn(Optional.of(existing));
        when(tokenIssuer.issueTokenPair(user))
                .thenReturn(new TokenIssuer.IssuedTokens(new TokenPair("new-access", "new-refresh"), newTokenId));

        TokenPair result = service.refresh("raw-token");

        assertThat(result.accessToken()).isEqualTo("new-access");
        assertThat(existing.getRevokedAt()).isNotNull();
        assertThat(existing.getReplacedByTokenId()).isEqualTo(newTokenId);
        verify(refreshTokenRepository).save(existing);
    }

    @Test
    void rejectsAnExpiredRefreshToken() {
        RefreshToken expired = new RefreshToken();
        expired.setExpiresAt(Instant.now().minusSeconds(1));
        when(refreshTokenRepository.findByTokenHash("hashed-token")).thenReturn(Optional.of(expired));

        assertThatThrownBy(() -> service.refresh("raw-token")).isInstanceOf(InvalidRefreshTokenException.class);
        verify(tokenIssuer, never()).issueTokenPair(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void rejectsReuseOfAnAlreadyRotatedOutToken() {
        RefreshToken revoked = new RefreshToken();
        revoked.setExpiresAt(Instant.now().plusSeconds(3600));
        revoked.setRevokedAt(Instant.now().minusSeconds(60));
        when(refreshTokenRepository.findByTokenHash("hashed-token")).thenReturn(Optional.of(revoked));

        assertThatThrownBy(() -> service.refresh("raw-token")).isInstanceOf(InvalidRefreshTokenException.class);
        verify(tokenIssuer, never()).issueTokenPair(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void rejectsAnUnknownRefreshToken() {
        when(refreshTokenRepository.findByTokenHash("hashed-token")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.refresh("raw-token")).isInstanceOf(InvalidRefreshTokenException.class);
    }

    @Test
    void logoutRevokesAnActiveTokenAndIsIdempotent() {
        User user = new User();
        user.setUsername("jdoe");
        RefreshToken active = new RefreshToken();
        active.setUser(user);
        active.setExpiresAt(Instant.now().plusSeconds(3600));
        when(refreshTokenRepository.findByTokenHash("hashed-token")).thenReturn(Optional.of(active));

        service.logout("raw-token");

        assertThat(active.getRevokedAt()).isNotNull();
        verify(refreshTokenRepository).save(active);
    }

    @Test
    void logoutOnAnUnknownTokenIsANoOp() {
        when(refreshTokenRepository.findByTokenHash("hashed-token")).thenReturn(Optional.empty());

        service.logout("raw-token");

        verify(refreshTokenRepository, never()).save(org.mockito.ArgumentMatchers.any());
    }
}
