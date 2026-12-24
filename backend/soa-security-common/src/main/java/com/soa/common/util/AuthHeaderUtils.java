package com.soa.common.util;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

public final class AuthHeaderUtils {

    private AuthHeaderUtils() {}

    public static String decodeAuthName(String b64, String raw) {
        if (b64 != null && !b64.isBlank()) {
            try {
                return new String(Base64.getDecoder().decode(b64), StandardCharsets.UTF_8);
            } catch (IllegalArgumentException ignored) {
            }
        }
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return URLDecoder.decode(raw, StandardCharsets.UTF_8);
        } catch (IllegalArgumentException ex) {
            return raw;
        }
    }
}
