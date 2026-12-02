package com.shahbazcom.sales.infrastructure.websocket;

import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

/**
 * STOMP-over-SockJS endpoint at /ws for admin-facing real-time notifications (new invoice,
 * payment received, low stock). A simple in-memory broker is sufficient for a single backend
 * instance - a multi-instance deployment would need an external broker relay (RabbitMQ STOMP
 * plugin, etc.), explicitly out of scope for this phase (see docs/IMPLEMENTATION_PLAN.md
 * Phase 9, "cloud deployment").
 */
@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private final JwtHandshakeInterceptor handshakeInterceptor;

    public WebSocketConfig(JwtHandshakeInterceptor handshakeInterceptor) {
        this.handshakeInterceptor = handshakeInterceptor;
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        registry.enableSimpleBroker("/topic");
        registry.setApplicationDestinationPrefixes("/app");
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws").setAllowedOriginPatterns("*").addInterceptors(handshakeInterceptor).withSockJS();
    }
}
