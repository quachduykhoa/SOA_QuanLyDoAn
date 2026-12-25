package com.soa.chat.config;

import com.soa.chat.service.ChatService;
import com.soa.chat.service.WsTicketService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.config.annotation.*;
import org.springframework.web.socket.server.HandshakeInterceptor;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.Arrays;
import java.util.Map;

@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private final WsTicketService wsTicketService;
    private final ChatService chatService;
    private final String[] allowedOrigins;

    public WebSocketConfig(
            WsTicketService wsTicketService,
            ChatService chatService,
            @Value("${app.cors.allowed-origins:http://localhost:*,http://127.0.0.1:*}") String originsRaw) {
        this.wsTicketService = wsTicketService;
        this.chatService = chatService;
        this.allowedOrigins = Arrays.stream(originsRaw.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toArray(String[]::new);
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry config) {
        config.enableSimpleBroker("/topic");
        config.setApplicationDestinationPrefixes("/app");
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws/chat").setAllowedOriginPatterns(allowedOrigins).addInterceptors(new HandshakeInterceptor() {
            @Override
            public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response,
                                           WebSocketHandler wsHandler, Map<String, Object> attributes) {
                String ticket = UriComponentsBuilder.fromUri(request.getURI()).build().getQueryParams().getFirst("ticket");
                return wsTicketService.consumeTicket(ticket).map(session -> {
                    attributes.put("authRole", session.authRole());
                    attributes.put("authMaDinhDanh", session.authMaDinhDanh());
                    attributes.put("authName", session.authName());
                    return true;
                }).orElseGet(() -> {
                    response.setStatusCode(HttpStatus.UNAUTHORIZED);
                    return false;
                });
            }

            @Override
            public void afterHandshake(ServerHttpRequest req, ServerHttpResponse res, WebSocketHandler h, Exception ex) {}
        });
    }

    private String getAttr(Map<String, Object> attrs, String key) {
        if (attrs == null) return "";
        Object val = attrs.get(key);
        return val != null ? String.valueOf(val) : "";
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(new ChannelInterceptor() {
            @Override
            public Message<?> preSend(Message<?> message, MessageChannel channel) {
                StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
                if (accessor == null || accessor.getCommand() == null) return message;
                Map<String, Object> attrs = accessor.getSessionAttributes();
                String role = getAttr(attrs, "authRole");
                String maDinhDanh = getAttr(attrs, "authMaDinhDanh");
                StompCommand cmd = accessor.getCommand();

                if (StompCommand.CONNECT.equals(cmd) && maDinhDanh.isBlank()) {
                    throw new SecurityException("Phiên WebSocket chưa được xác thực bằng One-Time Ticket");
                }
                if (StompCommand.SUBSCRIBE.equals(cmd) || StompCommand.SEND.equals(cmd)) {
                    String prefix = StompCommand.SUBSCRIBE.equals(cmd) ? "/topic/detai/" : "/app/chat/";
                    String dest = accessor.getDestination();
                    if (dest == null || !dest.startsWith(prefix)) {
                        throw new SecurityException("Đích kênh STOMP không hợp lệ");
                    }
                    chatService.verifyParticipant(dest.substring(prefix.length()).trim(), role, maDinhDanh);
                }
                return message;
            }
        });
    }
}
