package com.shahbazcom.sales.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.shahbazcom.sales.presentation.dto.auth.LoginRequest;
import com.shahbazcom.sales.presentation.dto.auth.LoginResponse;
import com.shahbazcom.sales.support.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/**
 * Confirms RBAC is actually enforced, not just configured: the admin-only user-management
 * endpoint must accept SUPER_ADMIN and reject the SALESMAN seed account.
 */
class RbacEnforcementIntegrationTest extends AbstractIntegrationTest {

    private static final String SEEDED_PASSWORD = "ChangeMe123!";
    private static final String ADMIN_ONLY_ENDPOINT = "/api/v1/users";

    @Test
    void superAdminCanListUsers() {
        String token = login("superadmin");

        ResponseEntity<String> response =
                restTemplate.exchange(ADMIN_ONLY_ENDPOINT, HttpMethod.GET, authorized(token), String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void salesmanIsForbiddenFromListingUsers() {
        String token = login("demo.salesman");

        ResponseEntity<String> response =
                restTemplate.exchange(ADMIN_ONLY_ENDPOINT, HttpMethod.GET, authorized(token), String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getBody()).contains("\"status\":403");
    }

    @Test
    void salesmanCanStillReadTheirOwnProfile() {
        String token = login("demo.salesman");

        ResponseEntity<String> response =
                restTemplate.exchange("/api/v1/users/me", HttpMethod.GET, authorized(token), String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void anonymousRequestsAreUnauthorizedNotForbidden() {
        ResponseEntity<String> response = restTemplate.getForEntity(ADMIN_ONLY_ENDPOINT, String.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    private String login(String username) {
        ResponseEntity<LoginResponse> response = restTemplate.postForEntity(
                "/api/v1/auth/login", new LoginRequest(username, SEEDED_PASSWORD), LoginResponse.class);
        return response.getBody().accessToken();
    }

    private HttpEntity<Void> authorized(String accessToken) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(accessToken);
        return new HttpEntity<>(headers);
    }
}
