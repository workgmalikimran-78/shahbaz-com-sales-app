package com.shahbazcom.sales.infrastructure.websocket;

import static org.assertj.core.api.Assertions.assertThat;

import com.shahbazcom.sales.domain.model.Role;
import com.shahbazcom.sales.domain.model.User;
import com.shahbazcom.sales.infrastructure.security.JwtTokenProvider;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.http.server.ServletServerHttpResponse;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class JwtHandshakeInterceptorTest {

    private final JwtTokenProvider jwtTokenProvider =
            new JwtTokenProvider("test-secret-at-least-32-bytes-long-xxxxxxxxxxxxxxxx", 15, 7);
    private final JwtHandshakeInterceptor interceptor = new JwtHandshakeInterceptor(jwtTokenProvider);

    @Test
    void allowsTheHandshakeForAnAdminFacingRole() throws Exception {
        String token = jwtTokenProvider.generateAccessToken(aUserWithRole("ADMIN"));
        Map<String, Object> attributes = new HashMap<>();

        boolean allowed = interceptor.beforeHandshake(requestWithToken(token), mockResponse(), null, attributes);

        assertThat(allowed).isTrue();
        assertThat(attributes).containsKey("userId");
    }

    @Test
    void rejectsTheHandshakeForASalesmanOnlyRole() throws Exception {
        String token = jwtTokenProvider.generateAccessToken(aUserWithRole("SALESMAN"));
        MockHttpServletResponse mockResponse = new MockHttpServletResponse();

        boolean allowed = interceptor.beforeHandshake(
                requestWithToken(token), new ServletServerHttpResponse(mockResponse), null, new HashMap<>());

        assertThat(allowed).isFalse();
        assertThat(mockResponse.getStatus()).isEqualTo(403);
    }

    @Test
    void rejectsTheHandshakeWhenNoTokenIsPresent() {
        MockHttpServletRequest mockRequest = new MockHttpServletRequest("GET", "/ws");
        MockHttpServletResponse mockResponse = new MockHttpServletResponse();

        boolean allowed = interceptor.beforeHandshake(
                new ServletServerHttpRequest(mockRequest),
                new ServletServerHttpResponse(mockResponse),
                null,
                new HashMap<>());

        assertThat(allowed).isFalse();
        assertThat(mockResponse.getStatus()).isEqualTo(401);
    }

    @Test
    void rejectsTheHandshakeForATamperedToken() throws Exception {
        String token = jwtTokenProvider.generateAccessToken(aUserWithRole("ADMIN"));
        String tampered = token.substring(0, token.length() - 2) + "xx";
        MockHttpServletResponse mockResponse = new MockHttpServletResponse();

        boolean allowed = interceptor.beforeHandshake(
                requestWithToken(tampered), new ServletServerHttpResponse(mockResponse), null, new HashMap<>());

        assertThat(allowed).isFalse();
        assertThat(mockResponse.getStatus()).isEqualTo(401);
    }

    private ServletServerHttpRequest requestWithToken(String token) {
        MockHttpServletRequest mockRequest = new MockHttpServletRequest("GET", "/ws");
        mockRequest.setQueryString("token=" + token);
        return new ServletServerHttpRequest(mockRequest);
    }

    private ServletServerHttpResponse mockResponse() {
        return new ServletServerHttpResponse(new MockHttpServletResponse());
    }

    private User aUserWithRole(String roleCode) throws Exception {
        User user = new User();
        user.setUsername("jdoe");
        user.setEmail("jdoe@example.com");
        user.setFullName("J Doe");
        user.setPasswordHash("irrelevant");

        Role role = new Role();
        role.setCode(roleCode);
        role.setName(roleCode);
        user.setRoles(Set.of(role));

        Field field = User.class.getDeclaredField("id");
        field.setAccessible(true);
        field.set(user, UUID.randomUUID());
        return user;
    }
}
