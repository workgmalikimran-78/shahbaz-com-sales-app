package com.shahbazcom.sales.infrastructure.websocket;

import com.shahbazcom.sales.infrastructure.security.JwtTokenProvider;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * Validates the JWT access token on the WebSocket handshake - STOMP/SockJS has no header-based
 * auth equivalent to a normal REST Bearer token, so the client passes it as a query param
 * (?token=...) instead (see docs/ARCHITECTURE.md §8 and web-app's websocket client). "/ws/**" is
 * permitAll in SecurityConfig precisely because THIS interceptor is the real gate, not the
 * normal JwtAuthenticationFilter. Limited to admin/management-facing roles - this channel is for
 * staff notifications (new invoice, payment received, low stock), not the salesman app.
 */
@Component
public class JwtHandshakeInterceptor implements HandshakeInterceptor {

    private static final Set<String> ADMIN_FACING_ROLES =
            Set.of("SUPER_ADMIN", "ADMIN", "SALES_MANAGER", "ACCOUNTANT", "INVENTORY_MANAGER");

    private final JwtTokenProvider jwtTokenProvider;

    public JwtHandshakeInterceptor(JwtTokenProvider jwtTokenProvider) {
        this.jwtTokenProvider = jwtTokenProvider;
    }

    @Override
    public boolean beforeHandshake(
            ServerHttpRequest request,
            ServerHttpResponse response,
            WebSocketHandler wsHandler,
            Map<String, Object> attributes) {
        String token = extractToken(request.getURI());
        if (token == null) {
            response.setStatusCode(HttpStatus.UNAUTHORIZED);
            return false;
        }
        try {
            Claims claims = jwtTokenProvider.parseAndValidate(token);
            @SuppressWarnings("unchecked")
            List<String> roles = claims.get("roles", List.class);
            if (roles == null || roles.stream().noneMatch(ADMIN_FACING_ROLES::contains)) {
                response.setStatusCode(HttpStatus.FORBIDDEN);
                return false;
            }
            attributes.put("userId", jwtTokenProvider.getUserId(claims));
            attributes.put("username", claims.get("username", String.class));
            return true;
        } catch (JwtException e) {
            response.setStatusCode(HttpStatus.UNAUTHORIZED);
            return false;
        }
    }

    @Override
    public void afterHandshake(
            ServerHttpRequest request, ServerHttpResponse response, WebSocketHandler wsHandler, Exception exception) {
        // nothing to do
    }

    private String extractToken(URI uri) {
        String token = UriComponentsBuilder.fromUri(uri)
                .build()
                .getQueryParams()
                .getFirst("token");
        return token == null ? null : java.net.URLDecoder.decode(token, StandardCharsets.UTF_8);
    }
}
