package com.shahbazcom.sales.domain.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class AccountLockoutPolicyTest {

    private final AccountLockoutPolicy policy = new AccountLockoutPolicy(5);

    @Test
    void doesNotLockBelowTheThreshold() {
        assertThat(policy.shouldLock(4)).isFalse();
    }

    @Test
    void locksAtTheThreshold() {
        assertThat(policy.shouldLock(5)).isTrue();
    }

    @Test
    void locksAboveTheThreshold() {
        assertThat(policy.shouldLock(6)).isTrue();
    }
}
