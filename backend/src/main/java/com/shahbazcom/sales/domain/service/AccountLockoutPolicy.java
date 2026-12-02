package com.shahbazcom.sales.domain.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class AccountLockoutPolicy {

    private final int maxFailedAttempts;

    public AccountLockoutPolicy(@Value("${app.security.max-failed-login-attempts}") int maxFailedAttempts) {
        this.maxFailedAttempts = maxFailedAttempts;
    }

    public boolean shouldLock(int failedAttemptsAfterThisFailure) {
        return failedAttemptsAfterThisFailure >= maxFailedAttempts;
    }
}
