package com.soa.chat.helper;

import com.soa.chat.service.WsTicketService.TicketSession;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;

@Component
public class WsTicketHelper {

    public static final long TICKET_TTL_SECONDS = 30L;
    private final SecureRandom secureRandom = new SecureRandom();

    public String generateToken() {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public TicketSession buildSession(String role, String maDinhDanh, String name) {
        String safeRole = role != null ? role.trim() : "";
        String safeName = name != null ? name.trim() : "";
        Instant expiresAt = Instant.now().plusSeconds(TICKET_TTL_SECONDS);
        return new TicketSession(safeRole, maDinhDanh.trim(), safeName, expiresAt);
    }

    public boolean isValid(TicketSession session) {
        return session != null && !session.expiresAt().isBefore(Instant.now());
    }

    public void pruneExpired(Map<String, TicketSession> store) {
        Instant now = Instant.now();
        store.entrySet().removeIf(e -> e.getValue().expiresAt().isBefore(now));
    }
}
