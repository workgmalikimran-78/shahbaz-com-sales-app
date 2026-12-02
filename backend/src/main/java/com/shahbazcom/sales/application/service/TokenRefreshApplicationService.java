package com.shahbazcom.sales.application.service;

import com.shahbazcom.sales.application.exception.InvalidRefreshTokenException;
import com.shahbazcom.sales.domain.model.LoginAuditLog;
import com.shahbazcom.sales.domain.model.RefreshToken;
import com.shahbazcom.sales.domain.model.User;
import com.shahbazcom.sales.domain.model.enums.LoginEventType;
import com.shahbazcom.sales.domain.repository.LoginAuditLogRepository;
import com.shahbazcom.sales.domain.repository.RefreshTokenRepository;
import com.shahbazcom.sales.infrastructure.security.JwtTokenProvider;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TokenRefreshApplicationService {

    private final RefreshTokenRepository refreshTokenRepository;
    private final LoginAuditLogRepository loginAuditLogRepository;
    private final JwtTokenProvider jwtTokenProvider;
    private final TokenIssuer tokenIssuer;

    public TokenRefreshApplicationService(
            RefreshTokenRepository refreshTokenRepository,
            LoginAuditLogRepository loginAuditLogRepository,
            JwtTokenProvider jwtTokenProvider,
            TokenIssuer tokenIssuer) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.loginAuditLogRepository = loginAuditLogRepository;
        this.jwtTokenProvider = jwtTokenProvider;
        this.tokenIssuer = tokenIssuer;
    }

    @Transactional
    public TokenPair refresh(String rawRefreshToken) {
        RefreshToken existing = refreshTokenRepository
                .findByTokenHash(jwtTokenProvider.hashToken(rawRefreshToken))
                .orElseThrow(InvalidRefreshTokenException::new);

        if (existing.getRevokedAt() != null) {
            // Reuse of an already-rotated-out token is treated as a compromise signal:
            // revoke the whole chain from here by revoking this one again is a no-op, so
            // instead we simply refuse - this token can never be exchanged again.
            throw new InvalidRefreshTokenException();
        }

        if (existing.getExpiresAt().isBefore(Instant.now())) {
            throw new InvalidRefreshTokenException();
        }

        User user = existing.getUser();
        existing.setRevokedAt(Instant.now());

        TokenIssuer.IssuedTokens issued = tokenIssuer.issueTokenPair(user);
        existing.setReplacedByTokenId(issued.refreshTokenId());
        refreshTokenRepository.save(existing);

        recordAudit(user, LoginEventType.TOKEN_REFRESH);

        return issued.tokenPair();
    }

    @Transactional
    public void logout(String rawRefreshToken) {
        refreshTokenRepository
                .findByTokenHash(jwtTokenProvider.hashToken(rawRefreshToken))
                .ifPresent(token -> {
                    if (token.getRevokedAt() == null) {
                        token.setRevokedAt(Instant.now());
                        refreshTokenRepository.save(token);
                        recordAudit(token.getUser(), LoginEventType.LOGOUT);
                    }
                });
    }

    private void recordAudit(User user, LoginEventType eventType) {
        LoginAuditLog log = new LoginAuditLog();
        log.setUser(user);
        log.setUsernameAttempted(user.getUsername());
        log.setEventType(eventType);
        log.setOccurredAt(Instant.now());
        loginAuditLogRepository.save(log);
    }
}
