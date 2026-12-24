package com.soa.chat.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class WsTicketService {

    public static final long TICKET_TTL_SECONDS = 30L;
    private static final String KEY_PREFIX = "qnu:ws:ticket:";

    public record TicketSession(String authRole, String authMaDinhDanh, String authName, Instant expiresAt) {}

    private final SecureRandom secureRandom = new SecureRandom();
    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
    private final StringRedisTemplate redisTemplate;
    private final Map<String, TicketSession> fallbackStore = new ConcurrentHashMap<>();

    public WsTicketService() {
        this(null);
    }

    @Autowired
    public WsTicketService(@Autowired(required = false) StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    public String issueTicket(String authRole, String authMaDinhDanh, String authName) {
        if (authMaDinhDanh == null || authMaDinhDanh.isBlank()) {
            throw new SecurityException("Bạn cần đăng nhập để lấy vé kết nối chat realtime");
        }
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        TicketSession session = new TicketSession(
                safe(authRole), authMaDinhDanh.trim(), safe(authName),
                Instant.now().plusSeconds(TICKET_TTL_SECONDS));
        if (redisTemplate != null) {
            try {
                redisTemplate.opsForValue().set(KEY_PREFIX + token, objectMapper.writeValueAsString(session), Duration.ofSeconds(TICKET_TTL_SECONDS));
                return token;
            } catch (Exception ignored) {}
        }
        fallbackStore.put(token, session);
        return token;
    }

    public Optional<TicketSession> consumeTicket(String ticket) {
        if (ticket == null || ticket.isBlank()) return Optional.empty();
        String key = ticket.trim();
        if (redisTemplate != null) {
            try {
                String json = redisTemplate.opsForValue().getAndDelete(KEY_PREFIX + key);
                if (json == null) return Optional.empty();
                TicketSession s = objectMapper.readValue(json, TicketSession.class);
                return s.expiresAt().isBefore(Instant.now()) ? Optional.empty() : Optional.of(s);
            } catch (Exception ignored) {}
        }
        TicketSession session = fallbackStore.remove(key);
        if (session == null || session.expiresAt().isBefore(Instant.now())) return Optional.empty();
        return Optional.of(session);
    }

    private String safe(String v) {
        return v != null ? v.trim() : "";
    }
}
