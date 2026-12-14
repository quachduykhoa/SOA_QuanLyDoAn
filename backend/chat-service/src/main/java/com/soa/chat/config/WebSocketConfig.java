package com.soa.chat.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;
import org.springframework.web.socket.server.HandshakeInterceptor;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;

@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    @Override
    public void configureMessageBroker(MessageBrokerRegistry config) {
        config.enableSimpleBroker("/topic");
        config.setApplicationDestinationPrefixes("/app");
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        HandshakeInterceptor authHeaderInterceptor = new HandshakeInterceptor() {
            @Override
            public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response,
                                           WebSocketHandler wsHandler, Map<String, Object> attributes) {
                attributes.put("authRole", firstHeader(request, "X-Auth-Role"));
                attributes.put("authMaDinhDanh", firstHeader(request, "X-Auth-MaDinhDanh"));
                attributes.put("authName", decodeAuthName(firstHeader(request, "X-Auth-Name-B64"), firstHeader(request, "X-Auth-Name")));
                attributes.put("authUser", firstHeader(request, "X-Auth-User"));
                return true;
            }

            private String decodeAuthName(String b64, String raw) {
                if (b64 != null && !b64.isBlank()) {
                    try {
                        return new String(Base64.getDecoder().decode(b64.trim()), StandardCharsets.UTF_8);
                    } catch (IllegalArgumentException ignored) {}
                }
                if (raw != null && raw.contains("%")) {
                    try {
                        return URLDecoder.decode(raw, StandardCharsets.UTF_8);
                    } catch (IllegalArgumentException ignored) {}
                }
                return raw;
            }

            @Override
            public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response,
                                       WebSocketHandler wsHandler, Exception exception) {
            }

            private String firstHeader(ServerHttpRequest req, String name) {
                return req.getHeaders().getFirst(name) != null ? req.getHeaders().getFirst(name) : "";
            }
        };

        registry.addEndpoint("/ws/chat")
                .setAllowedOriginPatterns("*")
                .addInterceptors(authHeaderInterceptor);
    }
}
