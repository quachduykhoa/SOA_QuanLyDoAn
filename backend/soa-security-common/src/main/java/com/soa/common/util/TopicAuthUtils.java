package com.soa.common.util;

import java.util.Collection;
import java.util.Locale;
import java.util.Set;

public final class TopicAuthUtils {

    private static final Set<String> ADMIN_OR_MANAGER = Set.of("ADMIN", "QUAN_LY");
    public static final Set<String> APPROVED_TOPIC_STATUSES = Set.of(
            "DA_DUYET", "DANG_THUC_HIEN", "CHO_NGHIEM_THU", "DA_NGHIEM_THU");

    private TopicAuthUtils() {}

    public static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    public static String requireText(String value, String message) {
        if (isBlank(value)) throw new IllegalArgumentException(message);
        return value.trim();
    }

    public static String upperOrDefault(String value, String defaultValue) {
        return isBlank(value) ? defaultValue : value.trim().toUpperCase(Locale.ROOT);
    }

    public static boolean isParticipant(String maGvhd, String maSvChuNhiem,
                                        Collection<String> memberIds,
                                        String authRole, String authMaDinhDanh) {
        if (authRole != null && ADMIN_OR_MANAGER.contains(authRole)) return true;
        if (isBlank(authMaDinhDanh)) return false;
        if ("GIANG_VIEN".equals(authRole) && authMaDinhDanh.equals(maGvhd)) return true;
        if (authMaDinhDanh.equals(maSvChuNhiem)) return true;
        return memberIds != null && memberIds.contains(authMaDinhDanh);
    }

    public static void assertApprovedParticipant(String maDeTai, String trangThai,
                                                 String maGvhd, String maSvChuNhiem, Collection<String> memberIds,
                                                 String authRole, String authMaDinhDanh,
                                                 String unapprovedMsg, String forbiddenMsg) {
        if (trangThai == null || !APPROVED_TOPIC_STATUSES.contains(trangThai)) {
            throw new IllegalStateException(unapprovedMsg);
        }
        if (!isParticipant(maGvhd, maSvChuNhiem, memberIds, authRole, authMaDinhDanh)) {
            throw new SecurityException(forbiddenMsg);
        }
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
