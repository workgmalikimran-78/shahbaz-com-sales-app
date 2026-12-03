package com.shahbazcom.sales.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.PrintWriter;
import java.io.StringWriter;
import org.junit.jupiter.api.Test;

class RateLimitFilterTest {

    private final RateLimitFilter filter = new RateLimitFilter();

    @Test
    void nonApiPathsPassThroughWithoutBeingRateLimited() throws Exception {
        HttpServletRequest request = requestFor("/actuator/health", "10.0.0.1");
        HttpServletResponse response = mock(HttpServletResponse.class);
        FilterChain chain = mock(FilterChain.class);

        for (int i = 0; i < 500; i++) {
            filter.doFilterInternal(request, response, chain);
        }

        verify(chain, times(500)).doFilter(request, response);
    }

    @Test
    void authEndpointAllowsExactlyTenRequestsPerMinutePerIpThenReturns429() throws Exception {
        HttpServletRequest request = requestFor("/api/v1/auth/login", "10.0.0.2");
        FilterChain chain = mock(FilterChain.class);

        for (int i = 0; i < 10; i++) {
            HttpServletResponse response = mock(HttpServletResponse.class);
            filter.doFilterInternal(request, response, chain);
            verify(chain, times(1)).doFilter(request, response);
        }

        HttpServletResponse eleventhResponse = mockResponseCapturingBody();
        filter.doFilterInternal(request, eleventhResponse, chain);

        verify(eleventhResponse).setStatus(429);
        verify(chain, never()).doFilter(request, eleventhResponse);
    }

    @Test
    void differentIpsEachGetTheirOwnAuthBucket() throws Exception {
        FilterChain chain = mock(FilterChain.class);

        for (int i = 0; i < 10; i++) {
            filter.doFilterInternal(requestFor("/api/v1/auth/login", "10.0.0.3"), mock(HttpServletResponse.class), chain);
        }
        // a 10th-and-already-exhausted IP must not affect a brand new IP's own fresh bucket
        HttpServletResponse freshIpResponse = mock(HttpServletResponse.class);
        filter.doFilterInternal(requestFor("/api/v1/auth/login", "10.0.0.4"), freshIpResponse, chain);

        verify(chain, times(11)).doFilter(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
    }

    @Test
    void usesTheFirstXForwardedForEntryWhenPresentInsteadOfTheProxysOwnRemoteAddr() throws Exception {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getRequestURI()).thenReturn("/api/v1/auth/login");
        when(request.getHeader("X-Forwarded-For")).thenReturn("203.0.113.5, 10.0.0.1");
        when(request.getRemoteAddr()).thenReturn("10.0.0.1");
        FilterChain chain = mock(FilterChain.class);

        for (int i = 0; i < 10; i++) {
            filter.doFilterInternal(request, mock(HttpServletResponse.class), chain);
        }
        HttpServletResponse eleventhResponse = mockResponseCapturingBody();
        filter.doFilterInternal(request, eleventhResponse, chain);

        verify(eleventhResponse).setStatus(429);
    }

    private static HttpServletRequest requestFor(String uri, String remoteAddr) {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getRequestURI()).thenReturn(uri);
        when(request.getRemoteAddr()).thenReturn(remoteAddr);
        return request;
    }

    private static HttpServletResponse mockResponseCapturingBody() throws Exception {
        HttpServletResponse response = mock(HttpServletResponse.class);
        when(response.getWriter()).thenReturn(new PrintWriter(new StringWriter()));
        return response;
    }
}
