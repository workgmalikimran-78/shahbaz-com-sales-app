package com.shahbazcom.sales.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.shahbazcom.sales.presentation.dto.auth.LoginRequest;
import com.shahbazcom.sales.presentation.dto.auth.LoginResponse;
import com.shahbazcom.sales.presentation.dto.auth.RefreshTokenRequest;
import com.shahbazcom.sales.presentation.dto.auth.TokenPairResponse;
import com.shahbazcom.sales.support.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/**
 * Exercises the login -> refresh -> logout lifecycle against the seeded SUPER_ADMIN account
 * (see V9__seed_superadmin_and_demo_user.sql) through a real Postgres (Testcontainers), which
 * also smoke-tests all 9 Flyway migrations applying cleanly on a fresh database.
 */
class AuthControllerIntegrationTest extends AbstractIntegrationTest {

    private static final String SEEDED_PASSWORD = "ChangeMe123!";

    @Test
    void loginWithTheSeededSuperAdminSucceedsAndReturnsTokens() {
        ResponseEntity<LoginResponse> response = login("superadmin", SEEDED_PASSWORD);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().accessToken()).isNotBlank();
        assertThat(response.getBody().refreshToken()).isNotBlank();
        assertThat(response.getBody().user().roles()).contains("SUPER_ADMIN");
    }

    @Test
    void actuatorHealthReportsUpEvenWithoutMailOrWhatsappConfigured() {
        // Regression guard: adding spring-boot-starter-mail (Phase 7) auto-registers a
        // MailHealthIndicator that tries a real SMTP connection and drags the whole app to
        // DOWN when MAIL_HOST is unset - confirmed live against the dockerized backend. Whether
        // an optional notification channel is configured must never affect whether the app
        // itself reports healthy (see application.yml's management.health.mail.enabled=false).
        ResponseEntity<String> response = restTemplate.getForEntity("/actuator/health", String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).contains("\"status\":\"UP\"");
    }

    @Test
    void loginWithTheWrongPasswordReturns401() {
        ResponseEntity<String> response =
                restTemplate.postForEntity("/api/v1/auth/login", new LoginRequest("superadmin", "wrong-password"), String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void loginWithAnUnknownUsernameReturns401() {
        ResponseEntity<String> response =
                restTemplate.postForEntity("/api/v1/auth/login", new LoginRequest("no-such-user", "whatever123"), String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void refreshExchangesARefreshTokenForANewPairAndRevokesTheOldOne() {
        LoginResponse loginResponse = login("demo.salesman", SEEDED_PASSWORD).getBody();

        ResponseEntity<TokenPairResponse> refreshResponse = restTemplate.postForEntity(
                "/api/v1/auth/refresh", new RefreshTokenRequest(loginResponse.refreshToken()), TokenPairResponse.class);

        assertThat(refreshResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(refreshResponse.getBody().refreshToken()).isNotEqualTo(loginResponse.refreshToken());

        // the old refresh token must now be rejected (rotated out)
        ResponseEntity<String> reuseAttempt = restTemplate.postForEntity(
                "/api/v1/auth/refresh", new RefreshTokenRequest(loginResponse.refreshToken()), String.class);
        assertThat(reuseAttempt.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void logoutRevokesTheRefreshTokenSoItCanNoLongerBeUsed() {
        LoginResponse loginResponse = login("demo.salesman", SEEDED_PASSWORD).getBody();

        ResponseEntity<Void> logoutResponse = restTemplate.postForEntity(
                "/api/v1/auth/logout", new RefreshTokenRequest(loginResponse.refreshToken()), Void.class);
        assertThat(logoutResponse.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);

        ResponseEntity<String> refreshAfterLogout = restTemplate.postForEntity(
                "/api/v1/auth/refresh", new RefreshTokenRequest(loginResponse.refreshToken()), String.class);
        assertThat(refreshAfterLogout.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    private ResponseEntity<LoginResponse> login(String username, String password) {
        return restTemplate.postForEntity("/api/v1/auth/login", new LoginRequest(username, password), LoginResponse.class);
    }
}
