package com.soa.auth.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class TokenBlacklistService {

    private static final Logger log = LoggerFactory.getLogger(TokenBlacklistService.class);
    public static final String REVOKED_USER_PREFIX = "qnu:revoked:user:";
    public static final String ACTIVE_SESSION_PREFIX = "qnu:session:active:";
    private static final String MFA_CHALLENGE_PREFIX = "qnu:mfa:";
    private static final Duration BLACKLIST_TTL = Duration.ofMinutes(16);
    private static final Duration MFA_TTL = Duration.ofMinutes(3);

    private final StringRedisTemplate redis;
    private final Map<String, String> localMfa = new ConcurrentHashMap<>();

    public TokenBlacklistService(@Autowired(required = false) StringRedisTemplate redis) {
        this.redis = redis;
    }

    public void setActiveSession(String username, String sessionId) {
        if (redis == null || username == null || username.isBlank() || sessionId == null) return;
        try {
            redis.opsForValue().set(ACTIVE_SESSION_PREFIX + username.trim(), sessionId, BLACKLIST_TTL);
        } catch (Exception e) {
            log.warn("Không thể lưu phiên hoạt động vào Redis cho '{}': {}", username, e.getMessage());
        }
    }

    public void revokeUserTokens(String username) {
        if (redis == null || username == null || username.isBlank()) return;
        try {
            redis.delete(ACTIVE_SESSION_PREFIX + username.trim());
            redis.opsForValue().set(REVOKED_USER_PREFIX + username.trim(), String.valueOf(System.currentTimeMillis()), BLACKLIST_TTL);
        } catch (Exception e) {
            log.warn("Không thể ghi cờ thu hồi JWT vào Redis cho '{}': {}", username, e.getMessage());
        }
    }

    public void saveMfaChallenge(String mfaToken, String username) {
        if (mfaToken == null || username == null) return;
        try {
            if (redis != null) {
                redis.opsForValue().set(MFA_CHALLENGE_PREFIX + mfaToken, username, MFA_TTL);
                return;
            }
        } catch (Exception ignored) {}
        localMfa.put(mfaToken, username);
    }

    public String getMfaUsername(String mfaToken) {
        if (mfaToken == null || mfaToken.isBlank()) return null;
        try {
            if (redis != null) {
                String val = redis.opsForValue().get(MFA_CHALLENGE_PREFIX + mfaToken);
                if (val != null) return val;
            }
        } catch (Exception ignored) {}
        return localMfa.get(mfaToken);
    }

    public void deleteMfaChallenge(String mfaToken) {
        if (mfaToken == null || mfaToken.isBlank()) return;
        localMfa.remove(mfaToken);
        try {
            if (redis != null) redis.delete(MFA_CHALLENGE_PREFIX + mfaToken);
        } catch (Exception ignored) {}
    }
}
