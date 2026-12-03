package com.shahbazcom.sales.infrastructure.security;

import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Per-client-IP rate limiting, in-memory (bucket4j) - correct for this app's actual scale (a
 * single SME business), not a distributed/Redis-backed limiter. Two tiers: a tight bucket on
 * {@code /api/v1/auth/**} (brute-force/credential-stuffing protection across many usernames,
 * layered on top of {@link com.shahbazcom.sales.domain.service.AccountLockoutPolicy}'s existing
 * per-username lockout, which this does not replace) and a looser bucket across the rest of the
 * API as a blunt abuse backstop. Not applied to non-API paths (actuator/swagger) so health checks
 * and docs browsing are never affected.
 */
@Component
public class RateLimitFilter extends OncePerRequestFilter {

    private static final int AUTH_CAPACITY = 10;
    private static final Duration AUTH_PERIOD = Duration.ofMinutes(1);
    private static final int GLOBAL_CAPACITY = 300;
    private static final Duration GLOBAL_PERIOD = Duration.ofMinutes(1);

    private final ConcurrentHashMap<String, Bucket> authBucketsByIp = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Bucket> globalBucketsByIp = new ConcurrentHashMap<>();

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String path = request.getRequestURI();
        if (!path.startsWith("/api/v1/")) {
            chain.doFilter(request, response);
            return;
        }

        String clientIp = clientIp(request);

        if (path.startsWith("/api/v1/auth/")) {
            Bucket authBucket = authBucketsByIp.computeIfAbsent(clientIp, ip -> newBucket(AUTH_CAPACITY, AUTH_PERIOD));
            if (!authBucket.tryConsume(1)) {
                tooManyRequests(response);
                return;
            }
        }

        Bucket globalBucket = globalBucketsByIp.computeIfAbsent(clientIp, ip -> newBucket(GLOBAL_CAPACITY, GLOBAL_PERIOD));
        if (!globalBucket.tryConsume(1)) {
            tooManyRequests(response);
            return;
        }

        chain.doFilter(request, response);
    }

    private static Bucket newBucket(int capacity, Duration period) {
        return Bucket.builder().addLimit(Bandwidth.builder().capacity(capacity).refillGreedy(capacity, period).build()).build();
    }

    /**
     * Cloud Run (and any load balancer in front of the app) terminates the client's real TCP
     * connection and forwards it, so {@code request.getRemoteAddr()} would otherwise always
     * return the proxy's own address, not the client's - {@code X-Forwarded-For}'s first entry is
     * the original client. Trusted here because this app's only deployment targets (local Docker
     * Compose, Cloud Run) both put a proxy in front that sets this header itself; it is never
     * client-settable in those environments.
     */
    private static String clientIp(HttpServletRequest request) {
        String forwardedFor = request.getHeader("X-Forwarded-For");
        if (forwardedFor != null && !forwardedFor.isBlank()) {
            return forwardedFor.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    private static void tooManyRequests(HttpServletResponse response) throws IOException {
        response.setStatus(429);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.getWriter().write("{\"error\":\"Too many requests. Please slow down and try again shortly.\"}");
    }
}
