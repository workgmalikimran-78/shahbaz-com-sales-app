package com.shahbazcom.sales.application.service;

import com.shahbazcom.sales.application.exception.AccountDeactivatedException;
import com.shahbazcom.sales.application.exception.InvalidCredentialsException;
import com.shahbazcom.sales.domain.model.LoginAuditLog;
import com.shahbazcom.sales.domain.model.User;
import com.shahbazcom.sales.domain.model.enums.LoginEventType;
import com.shahbazcom.sales.domain.model.enums.UserStatus;
import com.shahbazcom.sales.domain.repository.LoginAuditLogRepository;
import com.shahbazcom.sales.domain.repository.UserRepository;
import com.shahbazcom.sales.domain.service.AccountLockoutPolicy;
import com.shahbazcom.sales.domain.service.PasswordPolicy;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthApplicationService {

    private final UserRepository userRepository;
    private final LoginAuditLogRepository loginAuditLogRepository;
    private final PasswordPolicy passwordPolicy;
    private final AccountLockoutPolicy accountLockoutPolicy;
    private final TokenIssuer tokenIssuer;

    public AuthApplicationService(
            UserRepository userRepository,
            LoginAuditLogRepository loginAuditLogRepository,
            PasswordPolicy passwordPolicy,
            AccountLockoutPolicy accountLockoutPolicy,
            TokenIssuer tokenIssuer) {
        this.userRepository = userRepository;
        this.loginAuditLogRepository = loginAuditLogRepository;
        this.passwordPolicy = passwordPolicy;
        this.accountLockoutPolicy = accountLockoutPolicy;
        this.tokenIssuer = tokenIssuer;
    }

    @Transactional
    public AuthResult login(String username, String rawPassword, String ipAddress, String userAgent) {
        User user = userRepository.findByUsername(username).orElse(null);

        if (user == null) {
            recordAudit(null, username, LoginEventType.LOGIN_FAILURE, ipAddress, userAgent);
            throw new InvalidCredentialsException();
        }

        if (!user.isActive()) {
            recordAudit(user, username, LoginEventType.LOGIN_FAILURE, ipAddress, userAgent);
            throw new AccountDeactivatedException();
        }

        if (!passwordPolicy.matches(rawPassword, user.getPasswordHash())) {
            user.setFailedLoginAttempts(user.getFailedLoginAttempts() + 1);
            if (accountLockoutPolicy.shouldLock(user.getFailedLoginAttempts())) {
                user.setStatus(UserStatus.LOCKED);
                userRepository.save(user);
                recordAudit(user, username, LoginEventType.ACCOUNT_LOCKED, ipAddress, userAgent);
            } else {
                userRepository.save(user);
                recordAudit(user, username, LoginEventType.LOGIN_FAILURE, ipAddress, userAgent);
            }
            throw new InvalidCredentialsException();
        }

        user.setFailedLoginAttempts(0);
        user.setLastLoginAt(Instant.now());
        userRepository.save(user);

        TokenPair tokens = tokenIssuer.issueTokenPair(user).tokenPair();
        recordAudit(user, username, LoginEventType.LOGIN_SUCCESS, ipAddress, userAgent);

        return new AuthResult(user, tokens);
    }

    private void recordAudit(
            User user, String usernameAttempted, LoginEventType eventType, String ipAddress, String userAgent) {
        LoginAuditLog log = new LoginAuditLog();
        log.setUser(user);
        log.setUsernameAttempted(usernameAttempted);
        log.setEventType(eventType);
        log.setIpAddress(ipAddress);
        log.setUserAgent(userAgent);
        log.setOccurredAt(Instant.now());
        loginAuditLogRepository.save(log);
    }
}
