package com.soa.detai.service;

import com.soa.common.security.HmacSigner;
import com.soa.detai.entity.AuditLog;
import com.soa.detai.repository.AuditLogRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class AuditLogService {

    private static final String GENESIS_HASH = "0000000000000000000000000000000000000000000000000000000000000000";
    private static final DateTimeFormatter ISO_SECONDS = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");
    private final AuditLogRepository repository;

    public AuditLogService(AuditLogRepository repository) {
        this.repository = repository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public synchronized AuditLog record(String actorUser, String actorRole, String actorMaKhoa,
                                        String action, String resourceId, String detail) {
        String prevHash = repository.findTopByOrderByIdDesc()
                .map(AuditLog::getEntryHash)
                .orElse(GENESIS_HASH);

        LocalDateTime now = LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS);
        AuditLog entry = new AuditLog();
        entry.setActorUser(safe(actorUser, "SYSTEM"));
        entry.setActorRole(safe(actorRole, "SYSTEM"));
        entry.setActorMaKhoa(actorMaKhoa != null && !actorMaKhoa.isBlank() ? actorMaKhoa.trim() : null);
        entry.setAction(safe(action, "ACTION"));
        entry.setResourceId(safe(resourceId, "-"));
        entry.setDetail(detail != null ? detail : "");
        entry.setPrevHash(prevHash);
        entry.setCreatedAt(now);
        entry.setEntryHash(computeHash(entry));
        return repository.save(entry);
    }

    public List<AuditLog> getRecentLogs(String authRole) {
        if (!"ADMIN".equals(authRole) && !"QUAN_LY".equals(authRole)) {
            throw new SecurityException("Chỉ ADMIN hoặc QUAN_LY mới có quyền xem nhật ký kiểm toán");
        }
        return repository.findTop100ByOrderByIdDesc();
    }

    public Map<String, Object> verifyChain(String authRole) {
        if (!"ADMIN".equals(authRole) && !"QUAN_LY".equals(authRole)) {
            throw new SecurityException("Chỉ ADMIN hoặc QUAN_LY mới có quyền kiểm tra toàn vẹn nhật ký");
        }
        List<AuditLog> all = repository.findAllByOrderByIdAsc();
        String expectedPrev = GENESIS_HASH;
        Long brokenId = null;
        for (AuditLog entry : all) {
            if (!expectedPrev.equals(entry.getPrevHash()) || !computeHash(entry).equals(entry.getEntryHash())) {
                brokenId = entry.getId();
                break;
            }
            expectedPrev = entry.getEntryHash();
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("valid", brokenId == null);
        result.put("totalEntries", all.size());
        result.put("brokenAtId", brokenId);
        result.put("lastHash", expectedPrev);
        return result;
    }

    private String computeHash(AuditLog e) {
        String payload = String.join("|",
                safe(e.getPrevHash(), ""),
                safe(e.getActorUser(), ""),
                safe(e.getActorRole(), ""),
                safe(e.getActorMaKhoa(), ""),
                safe(e.getAction(), ""),
                safe(e.getResourceId(), ""),
                safe(e.getDetail(), ""),
                e.getCreatedAt() != null ? e.getCreatedAt().truncatedTo(ChronoUnit.SECONDS).format(ISO_SECONDS) : "");
        return HmacSigner.sha256Hex(payload);
    }

    private String safe(String v, String fallback) {
        return (v == null || v.isBlank()) ? fallback : v.trim();
    }
}
