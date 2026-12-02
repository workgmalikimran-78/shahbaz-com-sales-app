package com.shahbazcom.sales.domain.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

class PasswordPolicyTest {

    private final PasswordPolicy passwordPolicy = new PasswordPolicy(new BCryptPasswordEncoder());

    @Test
    void rejectsPasswordsShorterThanMinimumLength() {
        assertThat(passwordPolicy.isComplexEnough("abc123")).isFalse();
    }

    @Test
    void rejectsPasswordsWithoutADigit() {
        assertThat(passwordPolicy.isComplexEnough("abcdefgh")).isFalse();
    }

    @Test
    void rejectsPasswordsWithoutALetter() {
        assertThat(passwordPolicy.isComplexEnough("12345678")).isFalse();
    }

    @Test
    void acceptsAComplexEnoughPassword() {
        assertThat(passwordPolicy.isComplexEnough("ChangeMe123!")).isTrue();
    }

    @Test
    void hashedPasswordMatchesTheOriginalRawPassword() {
        String hash = passwordPolicy.hash("ChangeMe123!");
        assertThat(passwordPolicy.matches("ChangeMe123!", hash)).isTrue();
        assertThat(passwordPolicy.matches("WrongPassword1", hash)).isFalse();
    }
}
