package com.soa.common.util;

import java.util.Collection;
import java.util.Set;

public final class TopicAuthUtils {

    private static final Set<String> ADMIN_OR_MANAGER = Set.of("ADMIN", "QUAN_LY");

    private TopicAuthUtils() {}

    public static boolean isParticipant(String maGvhd, String maSvChuNhiem,
                                        Collection<String> memberIds,
                                        String authRole, String authMaDinhDanh) {
        if (authRole != null && ADMIN_OR_MANAGER.contains(authRole)) {
            return true;
        }
        if (authMaDinhDanh == null || authMaDinhDanh.isBlank()) {
            return false;
        }
        if ("GIANG_VIEN".equals(authRole) && authMaDinhDanh.equals(maGvhd)) {
            return true;
        }
        if (authMaDinhDanh.equals(maSvChuNhiem)) {
            return true;
        }
        return memberIds != null && memberIds.contains(authMaDinhDanh);
    }

    public static String nextCode(String prefix, Collection<String> existingCodes) {
        int max = 0;
        if (existingCodes != null) {
            for (String code : existingCodes) {
                if (code != null && code.startsWith(prefix)) {
                    try {
                        max = Math.max(max, Integer.parseInt(code.substring(prefix.length())));
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
        }
        int next = max + 1;
        return prefix + (next < 10 ? "0" + next : next);
    }
}
