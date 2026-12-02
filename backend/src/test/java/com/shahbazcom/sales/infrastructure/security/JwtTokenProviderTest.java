package com.shahbazcom.sales.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.shahbazcom.sales.domain.model.Role;
import com.shahbazcom.sales.domain.model.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import java.lang.reflect.Field;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class JwtTokenProviderTest {

    private final JwtTokenProvider jwtTokenProvider =
            new JwtTokenProvider("test-secret-at-least-32-bytes-long-xxxxxxxxxxxxxxxx", 15, 7);

    @Test
    void issuesAndParsesAnAccessTokenCarryingUserIdAndRoles() throws Exception {
        User user = aUserWithId(UUID.randomUUID(), "jdoe", "SALESMAN");

        String token = jwtTokenProvider.generateAccessToken(user);
        Claims claims = jwtTokenProvider.parseAndValidate(token);

        assertThat(jwtTokenProvider.getUserId(claims)).isEqualTo(user.getId());
        assertThat(claims.get("username", String.class)).isEqualTo("jdoe");
        List<String> roles = claims.get("roles", List.class);
        assertThat(roles).containsExactly("SALESMAN");
    }

    @Test
    void rejectsATamperedToken() {
        User user = aUserWithId(UUID.randomUUID(), "jdoe", "SALESMAN");
        String token = jwtTokenProvider.generateAccessToken(user);
        String tampered = token.substring(0, token.length() - 2) + "xx";

        assertThatThrownBy(() -> jwtTokenProvider.parseAndValidate(tampered)).isInstanceOf(JwtException.class);
    }

    @Test
    void rejectsATokenSignedWithADifferentSecret() {
        User user = aUserWithId(UUID.randomUUID(), "jdoe", "SALESMAN");
        String token = jwtTokenProvider.generateAccessToken(user);

        JwtTokenProvider otherProvider =
                new JwtTokenProvider("a-completely-different-secret-32-bytes-minimum-xx", 15, 7);

        assertThatThrownBy(() -> otherProvider.parseAndValidate(token)).isInstanceOf(JwtException.class);
    }

    @Test
    void opaqueRefreshTokensAreUniqueAndTheirHashIsDeterministic() {
        String tokenA = jwtTokenProvider.generateOpaqueRefreshToken();
        String tokenB = jwtTokenProvider.generateOpaqueRefreshToken();

        assertThat(tokenA).isNotEqualTo(tokenB);
        assertThat(jwtTokenProvider.hashToken(tokenA)).isEqualTo(jwtTokenProvider.hashToken(tokenA));
        assertThat(jwtTokenProvider.hashToken(tokenA)).isNotEqualTo(jwtTokenProvider.hashToken(tokenB));
    }

    private User aUserWithId(UUID id, String username, String roleCode) {
        User user = new User();
        user.setUsername(username);
        user.setEmail(username + "@example.com");
        user.setFullName(username);
        user.setPasswordHash("irrelevant");

        Role role = new Role();
        role.setCode(roleCode);
        role.setName(roleCode);
        user.setRoles(Set.of(role));

        setId(user, id);
        return user;
    }

    /** User#id is populated by Hibernate's @UuidGenerator at persist time; set it reflectively for this pure unit test. */
    private void setId(User user, UUID id) {
        try {
            Field idField = User.class.getDeclaredField("id");
            idField.setAccessible(true);
            idField.set(user, id);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
