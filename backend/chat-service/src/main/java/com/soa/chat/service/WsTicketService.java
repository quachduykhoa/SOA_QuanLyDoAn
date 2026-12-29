package com.soa.chat.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.soa.chat.helper.WsTicketHelper;
import com.soa.common.util.TopicAuthUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class WsTicketService {

    private static final Logger log = LoggerFactory.getLogger(WsTicketService.class);
    public static final long TICKET_TTL_SECONDS = WsTicketHelper.TICKET_TTL_SECONDS;
    private static final String KEY_PREFIX = "qnu:ws:ticket:";

    public record TicketSession(
            String authRole, String authMaDinhDanh, String authName, Instant expiresAt) {}

    private final StringRedisTemplate redis;
    private final ObjectMapper mapper;
    private final WsTicketHelper wsTicketHelper;
    private final Map<String, TicketSession> fallbackStore = new ConcurrentHashMap<>();

    @Autowired
    public WsTicketService(
            @Autowired(required = false) StringRedisTemplate redis,
            @Autowired(required = false) ObjectMapper mapper) {
        this.redis = redis;
        this.mapper = mapper != null
                ? mapper
                : new ObjectMapper().registerModule(new JavaTimeModule());
        this.wsTicketHelper = new WsTicketHelper();
    }

    public String issueTicket(String authRole, String authMaDinhDanh, String authName) {
        if (TopicAuthUtils.isBlank(authMaDinhDanh)) {
            throw new SecurityException("Bạn cần đăng nhập để lấy vé kết nối chat realtime");
        }
        String token = wsTicketHelper.generateToken();
        TicketSession session = wsTicketHelper.buildSession(authRole, authMaDinhDanh, authName);
        if (!saveToRedis(token, session)) {
            saveToFallback(token, session);
        }
        return token;
    }

    public Optional<TicketSession> consumeTicket(String ticket) {
        if (TopicAuthUtils.isBlank(ticket)) return Optional.empty();
        String key = ticket.trim();
        Optional<TicketSession> fromRedis = readFromRedis(key);
        return fromRedis.isPresent() ? fromRedis : readFromFallback(key);
    }

    private boolean saveToRedis(String token, TicketSession session) {
        if (redis == null) return false;
        try {
            String json = mapper.writeValueAsString(session);
            Duration ttl = Duration.ofSeconds(TICKET_TTL_SECONDS);
            redis.opsForValue().set(KEY_PREFIX + token, json, ttl);
            return true;
        } catch (Exception e) {
            log.warn("Redis lỗi khi cấp vé WS, chuyển sang bộ nhớ tạm: {}", e.getMessage());
            return false;
        }
    }

    private Optional<TicketSession> readFromRedis(String key) {
        if (redis == null) return Optional.empty();
        try {
            String json = redis.opsForValue().getAndDelete(KEY_PREFIX + key);
            if (json == null) return Optional.empty();
            TicketSession session = mapper.readValue(json, TicketSession.class);
            return wsTicketHelper.isValid(session) ? Optional.of(session) : Optional.empty();
        } catch (Exception e) {
            log.warn("Redis lỗi khi đọc vé WS, kiểm tra bộ nhớ tạm: {}", e.getMessage());
            return Optional.empty();
        }
    }

    private void saveToFallback(String token, TicketSession session) {
        wsTicketHelper.pruneExpired(fallbackStore);
        fallbackStore.put(token, session);
    }

    private Optional<TicketSession> readFromFallback(String key) {
        wsTicketHelper.pruneExpired(fallbackStore);
        TicketSession session = fallbackStore.remove(key);
        return wsTicketHelper.isValid(session) ? Optional.of(session) : Optional.empty();
    }
}
