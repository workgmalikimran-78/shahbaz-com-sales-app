package com.shahbazcom.sales.application.service;

import com.shahbazcom.sales.application.exception.PasswordResetTokenExpiredException;
import com.shahbazcom.sales.application.exception.WeakPasswordException;
import com.shahbazcom.sales.domain.model.LoginAuditLog;
import com.shahbazcom.sales.domain.model.PasswordResetToken;
import com.shahbazcom.sales.domain.model.User;
import com.shahbazcom.sales.domain.model.enums.LoginEventType;
import com.shahbazcom.sales.domain.repository.LoginAuditLogRepository;
import com.shahbazcom.sales.domain.repository.PasswordResetTokenRepository;
import com.shahbazcom.sales.domain.repository.UserRepository;
import com.shahbazcom.sales.domain.service.PasswordPolicy;
import com.shahbazcom.sales.infrastructure.security.JwtTokenProvider;
import java.time.Duration;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Phase 1 does not yet have email delivery (see docs/IMPLEMENTATION_PLAN.md Phase 7 -
 * Module 10 Email Integration). The reset token is generated and persisted, but with
 * nowhere to deliver it yet; it is logged at DEBUG only, clearly marked dev-only, so a
 * developer testing locally can retrieve it. requestReset() never reveals whether an
 * email is registered, to avoid leaking account existence.
 */
@Service
public class PasswordResetApplicationService {

    private static final Logger log = LoggerFactory.getLogger(PasswordResetApplicationService.class);
    private static final Duration RESET_TOKEN_TTL = Duration.ofMinutes(30);

    private final UserRepository userRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final LoginAuditLogRepository loginAuditLogRepository;
    private final PasswordPolicy passwordPolicy;
    private final JwtTokenProvider jwtTokenProvider;

    public PasswordResetApplicationService(
            UserRepository userRepository,
            PasswordResetTokenRepository passwordResetTokenRepository,
            LoginAuditLogRepository loginAuditLogRepository,
            PasswordPolicy passwordPolicy,
            JwtTokenProvider jwtTokenProvider) {
        this.userRepository = userRepository;
        this.passwordResetTokenRepository = passwordResetTokenRepository;
        this.loginAuditLogRepository = loginAuditLogRepository;
        this.passwordPolicy = passwordPolicy;
        this.jwtTokenProvider = jwtTokenProvider;
    }

    @Transactional
    public void requestReset(String email) {
        userRepository.findByEmail(email).ifPresent(user -> {
            String rawToken = jwtTokenProvider.generateOpaqueRefreshToken();

            PasswordResetToken token = new PasswordResetToken();
            token.setUser(user);
            token.setTokenHash(jwtTokenProvider.hashToken(rawToken));
            token.setExpiresAt(Instant.now().plus(RESET_TOKEN_TTL));
            passwordResetTokenRepository.save(token);

            log.debug("DEV ONLY - password reset token for {}: {}", user.getUsername(), rawToken);
        });
    }

    @Transactional
    public void confirmReset(String rawToken, String newPassword) {
        PasswordResetToken token = passwordResetTokenRepository
                .findByTokenHash(jwtTokenProvider.hashToken(rawToken))
                .filter(PasswordResetToken::isUsable)
                .orElseThrow(PasswordResetTokenExpiredException::new);

        if (!passwordPolicy.isComplexEnough(newPassword)) {
            throw new WeakPasswordException();
        }

        User user = token.getUser();
        user.setPasswordHash(passwordPolicy.hash(newPassword));
        userRepository.save(user);

        token.setUsedAt(Instant.now());
        passwordResetTokenRepository.save(token);

        LoginAuditLog auditLog = new LoginAuditLog();
        auditLog.setUser(user);
        auditLog.setUsernameAttempted(user.getUsername());
        auditLog.setEventType(LoginEventType.PASSWORD_RESET);
        auditLog.setOccurredAt(Instant.now());
        loginAuditLogRepository.save(auditLog);
    }
}
