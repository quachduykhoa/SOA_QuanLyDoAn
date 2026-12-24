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

    private final StringRedisTemplate redisTemplate;
    private final Map<String, String> localMfaFallback = new ConcurrentHashMap<>();

    public TokenBlacklistService(@Autowired(required = false) StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    public void setActiveSession(String username, String sessionId) {
        if (redisTemplate == null || username == null || username.isBlank() || sessionId == null) return;
        try {
            redisTemplate.opsForValue().set(
                    ACTIVE_SESSION_PREFIX + username.trim(),
                    sessionId,
                    BLACKLIST_TTL);
        } catch (Exception e) {
            log.warn("Không thể lưu phiên hoạt động vào Redis cho '{}': {}", username, e.getMessage());
        }
    }

    public void revokeUserTokens(String username) {
        if (redisTemplate == null || username == null || username.isBlank()) return;
        try {
            redisTemplate.delete(ACTIVE_SESSION_PREFIX + username.trim());
            redisTemplate.opsForValue().set(
                    REVOKED_USER_PREFIX + username.trim(),
                    String.valueOf(System.currentTimeMillis()),
                    BLACKLIST_TTL);
        } catch (Exception e) {
            log.warn("Không thể ghi cờ thu hồi JWT vào Redis cho '{}': {}", username, e.getMessage());
        }
    }

    public void saveMfaChallenge(String mfaToken, String username) {
        if (mfaToken == null || username == null) return;
        if (redisTemplate == null) {
            localMfaFallback.put(mfaToken, username);
            return;
        }
        try {
            redisTemplate.opsForValue().set(MFA_CHALLENGE_PREFIX + mfaToken, username, MFA_TTL);
        } catch (Exception e) {
            localMfaFallback.put(mfaToken, username);
        }
    }

    public String getMfaUsername(String mfaToken) {
        if (mfaToken == null || mfaToken.isBlank()) return null;
        if (redisTemplate == null) {
            return localMfaFallback.get(mfaToken);
        }
        try {
            String val = redisTemplate.opsForValue().get(MFA_CHALLENGE_PREFIX + mfaToken);
            return val != null ? val : localMfaFallback.get(mfaToken);
        } catch (Exception e) {
            return localMfaFallback.get(mfaToken);
        }
    }

    public void deleteMfaChallenge(String mfaToken) {
        if (mfaToken == null || mfaToken.isBlank()) return;
        localMfaFallback.remove(mfaToken);
        if (redisTemplate == null) return;
        try {
            redisTemplate.delete(MFA_CHALLENGE_PREFIX + mfaToken);
        } catch (Exception ignored) {
        }
    }
}
