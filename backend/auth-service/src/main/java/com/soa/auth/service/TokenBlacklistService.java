package com.soa.auth.service;

import com.soa.common.util.TopicAuthUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class TokenBlacklistService {

    private static final Logger log = LoggerFactory.getLogger(TokenBlacklistService.class);
    public static final String REVOKED_USER_PREFIX = "qnu:revoked:user:";
    public static final String ACTIVE_SESSION_PREFIX = "qnu:session:active:";
    private static final String MFA_PREFIX = "qnu:mfa:";
    private static final Duration BLACKLIST_TTL = Duration.ofMinutes(16);
    private static final Duration MFA_TTL = Duration.ofMinutes(3);

    private record Challenge(String username, Instant expiresAt) {}

    private final StringRedisTemplate redis;
    private final Map<String, Challenge> localMfa = new ConcurrentHashMap<>();

    public TokenBlacklistService(@Autowired(required = false) StringRedisTemplate redis) {
        this.redis = redis;
    }

    public void setActiveSession(String username, String sessionId) {
        if (TopicAuthUtils.isBlank(username) || sessionId == null) return;
        setRedisKey(ACTIVE_SESSION_PREFIX + username.trim(), sessionId, BLACKLIST_TTL);
    }

    public void revokeUserTokens(String username) {
        if (TopicAuthUtils.isBlank(username)) return;
        String user = username.trim();
        deleteRedisKey(ACTIVE_SESSION_PREFIX + user);
        setRedisKey(REVOKED_USER_PREFIX + user, String.valueOf(System.currentTimeMillis()), BLACKLIST_TTL);
    }

    public void saveMfaChallenge(String mfaToken, String username) {
        if (mfaToken == null || username == null) return;
        if (setRedisKey(MFA_PREFIX + mfaToken, username, MFA_TTL)) return;
        pruneExpired();
        localMfa.put(mfaToken, new Challenge(username, Instant.now().plus(MFA_TTL)));
    }

    public String getMfaUsername(String mfaToken) {
        if (TopicAuthUtils.isBlank(mfaToken)) return null;
        String fromRedis = getRedisKey(MFA_PREFIX + mfaToken);
        if (fromRedis != null) return fromRedis;
        return readLocalMfa(mfaToken);
    }

    public void deleteMfaChallenge(String mfaToken) {
        if (TopicAuthUtils.isBlank(mfaToken)) return;
        localMfa.remove(mfaToken);
        deleteRedisKey(MFA_PREFIX + mfaToken);
    }

    private boolean setRedisKey(String key, String value, Duration ttl) {
        if (redis == null) return false;
        try {
            redis.opsForValue().set(key, value, ttl);
            return true;
        } catch (Exception e) {
            log.warn("Redis lỗi khi ghi key '{}': {}", key, e.getMessage());
            return false;
        }
    }

    private String getRedisKey(String key) {
        if (redis == null) return null;
        try {
            return redis.opsForValue().get(key);
        } catch (Exception e) {
            log.warn("Redis lỗi khi đọc key '{}': {}", key, e.getMessage());
            return null;
        }
    }

    private void deleteRedisKey(String key) {
        if (redis == null) return;
        try {
            redis.delete(key);
        } catch (Exception e) {
            log.warn("Redis lỗi khi xóa key '{}': {}", key, e.getMessage());
        }
    }

    private String readLocalMfa(String mfaToken) {
        pruneExpired();
        Challenge challenge = localMfa.get(mfaToken);
        if (challenge == null || Instant.now().isAfter(challenge.expiresAt())) {
            localMfa.remove(mfaToken);
            return null;
        }
        return challenge.username();
    }

    private void pruneExpired() {
        Instant now = Instant.now();
        localMfa.entrySet().removeIf(e -> now.isAfter(e.getValue().expiresAt()));
    }
}
