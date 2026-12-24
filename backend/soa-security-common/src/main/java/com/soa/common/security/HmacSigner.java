package com.soa.common.security;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

public final class HmacSigner {

    public static final long MAX_CLOCK_SKEW_SECONDS = 30L;

    private HmacSigner() {}

    public static String signGateway(String secret, String method, String path,
                                     String user, String role, String maDinhDanh, String maKhoa, String timestamp) {
        String payload = String.join("|",
                safe(method).toUpperCase(), safe(path),
                safe(user), safe(role), safe(maDinhDanh), safe(maKhoa), safe(timestamp));
        return hmacSha256(secret, payload);
    }

    public static String signInternal(String secret, String method, String path, String timestamp) {
        String payload = String.join("|", "INTERNAL", safe(method).toUpperCase(), safe(path), safe(timestamp));
        return hmacSha256(secret, payload);
    }

    public static boolean isTimestampFresh(String timestamp) {
        if (timestamp == null || timestamp.isBlank()) return false;
        try {
            long ts = Long.parseLong(timestamp.trim());
            long now = Instant.now().getEpochSecond();
            return Math.abs(now - ts) <= MAX_CLOCK_SKEW_SECONDS;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    public static boolean constantTimeEquals(String expected, String actual) {
        if (expected == null || actual == null) return false;
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                actual.getBytes(StandardCharsets.UTF_8));
    }

    public static String sha256Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(safe(input).getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    private static String hmacSha256(String secret, String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(safe(secret).getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("HMAC-SHA256 failed", e);
        }
    }

    private static String safe(String v) {
        return v == null ? "" : v;
    }
}
