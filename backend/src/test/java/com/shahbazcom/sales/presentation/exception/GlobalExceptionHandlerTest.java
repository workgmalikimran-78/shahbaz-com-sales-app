package com.shahbazcom.sales.presentation.exception;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.shahbazcom.sales.application.exception.AccountDeactivatedException;
import com.shahbazcom.sales.application.exception.InvalidCredentialsException;
import com.shahbazcom.sales.application.exception.InvalidRefreshTokenException;
import com.shahbazcom.sales.application.exception.PasswordResetTokenExpiredException;
import com.shahbazcom.sales.application.exception.UserNotFoundException;
import com.shahbazcom.sales.application.exception.WeakPasswordException;
import jakarta.servlet.http.HttpServletRequest;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationDeniedException;

@ExtendWith(MockitoExtension.class)
class GlobalExceptionHandlerTest {

    @Mock private HttpServletRequest request;

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @BeforeEach
    void setUp() {
        when(request.getRequestURI()).thenReturn("/api/v1/test");
    }

    @Test
    void invalidCredentialsMapsTo401() {
        ResponseEntity<ApiErrorResponse> response =
                handler.handleInvalidCredentials(new InvalidCredentialsException(), request);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(response.getBody().path()).isEqualTo("/api/v1/test");
    }

    @Test
    void accountDeactivatedMapsTo403() {
        ResponseEntity<ApiErrorResponse> response =
                handler.handleAccountDeactivated(new AccountDeactivatedException(), request);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void invalidRefreshTokenMapsTo401() {
        ResponseEntity<ApiErrorResponse> response =
                handler.handleInvalidRefreshToken(new InvalidRefreshTokenException(), request);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void passwordResetTokenExpiredMapsTo400() {
        ResponseEntity<ApiErrorResponse> response =
                handler.handlePasswordResetTokenExpired(new PasswordResetTokenExpiredException(), request);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void weakPasswordMapsTo400() {
        ResponseEntity<ApiErrorResponse> response = handler.handleWeakPassword(new WeakPasswordException(), request);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void authorizationDeniedMapsTo403() {
        ResponseEntity<ApiErrorResponse> response = handler.handleAuthorizationDenied(
                new AuthorizationDeniedException("denied", new AuthorizationDecision(false)), request);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void userNotFoundMapsTo404() {
        ResponseEntity<ApiErrorResponse> response =
                handler.handleUserNotFound(new UserNotFoundException(UUID.randomUUID()), request);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void unexpectedExceptionMapsTo500AndDoesNotLeakInternalDetails() {
        ResponseEntity<ApiErrorResponse> response =
                handler.handleUnexpected(new RuntimeException("sensitive internal detail"), request);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody().message()).doesNotContain("sensitive internal detail");
    }
}
