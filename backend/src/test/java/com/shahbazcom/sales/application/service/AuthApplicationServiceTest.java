package com.shahbazcom.sales.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AuthApplicationServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private LoginAuditLogRepository loginAuditLogRepository;
    @Mock private PasswordPolicy passwordPolicy;
    @Mock private AccountLockoutPolicy accountLockoutPolicy;
    @Mock private TokenIssuer tokenIssuer;

    private AuthApplicationService service;

    @BeforeEach
    void setUp() {
        service = new AuthApplicationService(
                userRepository, loginAuditLogRepository, passwordPolicy, accountLockoutPolicy, tokenIssuer);
    }

    @Test
    void successfulLoginIssuesTokensResetsFailedAttemptsAndAuditsSuccess() {
        User user = activeUser("jdoe", 2);
        when(userRepository.findByUsername("jdoe")).thenReturn(Optional.of(user));
        when(passwordPolicy.matches("correct", user.getPasswordHash())).thenReturn(true);
        when(tokenIssuer.issueTokenPair(user))
                .thenReturn(new TokenIssuer.IssuedTokens(new TokenPair("access", "refresh"), java.util.UUID.randomUUID()));

        AuthResult result = service.login("jdoe", "correct", "127.0.0.1", "test-agent");

        assertThat(result.tokens().accessToken()).isEqualTo("access");
        assertThat(user.getFailedLoginAttempts()).isZero();
        assertThat(user.getLastLoginAt()).isNotNull();

        ArgumentCaptor<LoginAuditLog> auditCaptor = ArgumentCaptor.forClass(LoginAuditLog.class);
        verify(loginAuditLogRepository).save(auditCaptor.capture());
        assertThat(auditCaptor.getValue().getEventType()).isEqualTo(LoginEventType.LOGIN_SUCCESS);
    }

    @Test
    void wrongPasswordIncrementsFailedAttemptsAndThrowsWithoutLocking() {
        User user = activeUser("jdoe", 0);
        when(userRepository.findByUsername("jdoe")).thenReturn(Optional.of(user));
        when(passwordPolicy.matches("wrong", user.getPasswordHash())).thenReturn(false);
        when(accountLockoutPolicy.shouldLock(1)).thenReturn(false);

        assertThatThrownBy(() -> service.login("jdoe", "wrong", "127.0.0.1", "test-agent"))
                .isInstanceOf(InvalidCredentialsException.class);

        assertThat(user.getFailedLoginAttempts()).isEqualTo(1);
        assertThat(user.getStatus()).isEqualTo(UserStatus.ACTIVE);
        verify(tokenIssuer, never()).issueTokenPair(any());
    }

    @Test
    void wrongPasswordAtLockoutThresholdLocksTheAccountAndAuditsLockout() {
        User user = activeUser("jdoe", 4);
        when(userRepository.findByUsername("jdoe")).thenReturn(Optional.of(user));
        when(passwordPolicy.matches("wrong", user.getPasswordHash())).thenReturn(false);
        when(accountLockoutPolicy.shouldLock(5)).thenReturn(true);

        assertThatThrownBy(() -> service.login("jdoe", "wrong", "127.0.0.1", "test-agent"))
                .isInstanceOf(InvalidCredentialsException.class);

        assertThat(user.getStatus()).isEqualTo(UserStatus.LOCKED);

        ArgumentCaptor<LoginAuditLog> auditCaptor = ArgumentCaptor.forClass(LoginAuditLog.class);
        verify(loginAuditLogRepository).save(auditCaptor.capture());
        assertThat(auditCaptor.getValue().getEventType()).isEqualTo(LoginEventType.ACCOUNT_LOCKED);
    }

    @Test
    void deactivatedAccountIsRejectedBeforeCheckingThePassword() {
        User user = activeUser("jdoe", 0);
        user.setStatus(UserStatus.DEACTIVATED);
        when(userRepository.findByUsername("jdoe")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> service.login("jdoe", "whatever", "127.0.0.1", "test-agent"))
                .isInstanceOf(AccountDeactivatedException.class);

        verify(passwordPolicy, never()).matches(any(), any());
    }

    @Test
    void unknownUsernameIsRejectedAndAuditedWithoutLeakingWhetherTheAccountExists() {
        when(userRepository.findByUsername("ghost")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.login("ghost", "whatever", "127.0.0.1", "test-agent"))
                .isInstanceOf(InvalidCredentialsException.class);

        ArgumentCaptor<LoginAuditLog> auditCaptor = ArgumentCaptor.forClass(LoginAuditLog.class);
        verify(loginAuditLogRepository).save(auditCaptor.capture());
        assertThat(auditCaptor.getValue().getUser()).isNull();
        assertThat(auditCaptor.getValue().getEventType()).isEqualTo(LoginEventType.LOGIN_FAILURE);
    }

    private User activeUser(String username, int failedAttempts) {
        User user = new User();
        user.setUsername(username);
        user.setEmail(username + "@example.com");
        user.setFullName(username);
        user.setPasswordHash("hashed-password");
        user.setStatus(UserStatus.ACTIVE);
        user.setFailedLoginAttempts(failedAttempts);
        return user;
    }
}
