package com.soa.chat.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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

    private static final Logger log = LoggerFactory.getLogger(WsTicketService.class);
    public static final long TICKET_TTL_SECONDS = 30L;
    private static final String KEY_PREFIX = "qnu:ws:ticket:";

    public record TicketSession(String authRole, String authMaDinhDanh, String authName, Instant expiresAt) {}

    private final SecureRandom secureRandom = new SecureRandom();
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final Map<String, TicketSession> fallbackStore = new ConcurrentHashMap<>();

    @Autowired
    public WsTicketService(@Autowired(required = false) StringRedisTemplate redisTemplate,
                           @Autowired(required = false) ObjectMapper objectMapper) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper != null ? objectMapper : new ObjectMapper().registerModule(new JavaTimeModule());
    }

    private void pruneExpiredFallback() {
        Instant now = Instant.now();
        fallbackStore.entrySet().removeIf(entry -> entry.getValue().expiresAt().isBefore(now));
    }

    public String issueTicket(String authRole, String authMaDinhDanh, String authName) {
        if (authMaDinhDanh == null || authMaDinhDanh.isBlank()) {
            throw new SecurityException("Bạn cần đăng nhập để lấy vé kết nối chat realtime");
        }
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        TicketSession session = new TicketSession(
                authRole != null ? authRole.trim() : "",
                authMaDinhDanh.trim(),
                authName != null ? authName.trim() : "",
                Instant.now().plusSeconds(TICKET_TTL_SECONDS));
        if (redisTemplate != null) {
            try {
                redisTemplate.opsForValue().set(KEY_PREFIX + token, objectMapper.writeValueAsString(session), Duration.ofSeconds(TICKET_TTL_SECONDS));
                return token;
            } catch (Exception e) {
                log.warn("Redis unavailable when issuing WS ticket, using in-memory fallback: {}", e.getMessage());
            }
        }
        pruneExpiredFallback();
        fallbackStore.put(token, session);
        return token;
    }

    public Optional<TicketSession> consumeTicket(String ticket) {
        if (ticket == null || ticket.isBlank()) return Optional.empty();
        String key = ticket.trim();
        if (redisTemplate != null) {
            try {
                String json = redisTemplate.opsForValue().getAndDelete(KEY_PREFIX + key);
                if (json != null) {
                    TicketSession session = objectMapper.readValue(json, TicketSession.class);
                    return session.expiresAt().isBefore(Instant.now()) ? Optional.empty() : Optional.of(session);
                }
            } catch (Exception e) {
                log.warn("Redis unavailable when consuming WS ticket, checking in-memory fallback: {}", e.getMessage());
            }
        }
        pruneExpiredFallback();
        TicketSession session = fallbackStore.remove(key);
        return (session != null && !session.expiresAt().isBefore(Instant.now())) ? Optional.of(session) : Optional.empty();
    }
}
