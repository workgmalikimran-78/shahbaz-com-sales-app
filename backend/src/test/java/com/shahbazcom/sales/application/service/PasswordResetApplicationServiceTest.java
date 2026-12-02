package com.shahbazcom.sales.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.shahbazcom.sales.application.exception.PasswordResetTokenExpiredException;
import com.shahbazcom.sales.application.exception.WeakPasswordException;
import com.shahbazcom.sales.domain.model.PasswordResetToken;
import com.shahbazcom.sales.domain.model.User;
import com.shahbazcom.sales.domain.repository.LoginAuditLogRepository;
import com.shahbazcom.sales.domain.repository.PasswordResetTokenRepository;
import com.shahbazcom.sales.domain.repository.UserRepository;
import com.shahbazcom.sales.domain.service.PasswordPolicy;
import com.shahbazcom.sales.infrastructure.security.JwtTokenProvider;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PasswordResetApplicationServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private PasswordResetTokenRepository passwordResetTokenRepository;
    @Mock private LoginAuditLogRepository loginAuditLogRepository;
    @Mock private PasswordPolicy passwordPolicy;
    @Mock private JwtTokenProvider jwtTokenProvider;

    private PasswordResetApplicationService service;

    @BeforeEach
    void setUp() {
        service = new PasswordResetApplicationService(
                userRepository, passwordResetTokenRepository, loginAuditLogRepository, passwordPolicy, jwtTokenProvider);
    }

    @Test
    void requestResetPersistsATokenWhenTheEmailIsRegistered() {
        User user = new User();
        user.setUsername("jdoe");
        when(userRepository.findByEmail("jdoe@example.com")).thenReturn(Optional.of(user));
        when(jwtTokenProvider.generateOpaqueRefreshToken()).thenReturn("raw-token");
        when(jwtTokenProvider.hashToken("raw-token")).thenReturn("hashed-token");

        service.requestReset("jdoe@example.com");

        verify(passwordResetTokenRepository).save(any());
    }

    @Test
    void requestResetIsANoOpForAnUnknownEmailWithoutLeakingAnything() {
        when(userRepository.findByEmail("ghost@example.com")).thenReturn(Optional.empty());

        service.requestReset("ghost@example.com");

        verify(passwordResetTokenRepository, never()).save(any());
    }

    @Test
    void confirmResetUpdatesThePasswordAndMarksTheTokenUsed() {
        User user = new User();
        user.setUsername("jdoe");
        user.setPasswordHash("old-hash");

        PasswordResetToken token = new PasswordResetToken();
        token.setUser(user);
        token.setExpiresAt(Instant.now().plusSeconds(600));

        when(jwtTokenProvider.hashToken("raw-token")).thenReturn("hashed-token");
        when(passwordResetTokenRepository.findByTokenHash("hashed-token")).thenReturn(Optional.of(token));
        when(passwordPolicy.isComplexEnough("NewPassword1")).thenReturn(true);
        when(passwordPolicy.hash("NewPassword1")).thenReturn("new-hash");

        service.confirmReset("raw-token", "NewPassword1");

        assertThat(user.getPasswordHash()).isEqualTo("new-hash");
        assertThat(token.getUsedAt()).isNotNull();
        verify(loginAuditLogRepository).save(any());
    }

    @Test
    void confirmResetRejectsAnExpiredOrAlreadyUsedToken() {
        PasswordResetToken expired = new PasswordResetToken();
        expired.setExpiresAt(Instant.now().minusSeconds(1));
        when(jwtTokenProvider.hashToken("raw-token")).thenReturn("hashed-token");
        when(passwordResetTokenRepository.findByTokenHash("hashed-token")).thenReturn(Optional.of(expired));

        assertThatThrownBy(() -> service.confirmReset("raw-token", "NewPassword1"))
                .isInstanceOf(PasswordResetTokenExpiredException.class);
    }

    @Test
    void confirmResetRejectsAWeakNewPassword() {
        User user = new User();
        PasswordResetToken token = new PasswordResetToken();
        token.setUser(user);
        token.setExpiresAt(Instant.now().plusSeconds(600));

        when(jwtTokenProvider.hashToken("raw-token")).thenReturn("hashed-token");
        when(passwordResetTokenRepository.findByTokenHash("hashed-token")).thenReturn(Optional.of(token));
        when(passwordPolicy.isComplexEnough("weak")).thenReturn(false);

        assertThatThrownBy(() -> service.confirmReset("raw-token", "weak"))
                .isInstanceOf(WeakPasswordException.class);
    }
}
