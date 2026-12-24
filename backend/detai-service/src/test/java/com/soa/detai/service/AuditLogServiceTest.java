package com.soa.detai.service;

import com.soa.detai.entity.AuditLog;
import com.soa.detai.repository.AuditLogRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuditLogServiceTest {

    @Mock
    private AuditLogRepository repository;

    @InjectMocks
    private AuditLogService auditLogService;

    @Test
    void recordBuildsValidHashChainAndVerifyDetectsTampering() {
        List<AuditLog> store = new ArrayList<>();
        when(repository.findTopByOrderByIdDesc()).thenAnswer(inv ->
                store.isEmpty() ? Optional.empty() : Optional.of(store.get(store.size() - 1)));
        when(repository.save(any(AuditLog.class))).thenAnswer(inv -> {
            AuditLog log = inv.getArgument(0);
            log.setId((long) (store.size() + 1));
            store.add(log);
            return log;
        });
        when(repository.findAllByOrderByIdAsc()).thenAnswer(inv -> store);

        AuditLog first = auditLogService.record("quanly", "QUAN_LY", null, "DUYET_DE_TAI", "DT01", "Approved DT01");
        AuditLog second = auditLogService.record("ql_cntt", "QUAN_LY", "CNTT", "NGHIEM_THU", "DT02", "Accepted DT02");

        assertNotNull(first.getEntryHash());
        assertEquals(first.getEntryHash(), second.getPrevHash());

        Map<String, Object> validResult = auditLogService.verifyChain("ADMIN");
        assertEquals(true, validResult.get("valid"));
        assertEquals(2, validResult.get("totalEntries"));
        assertNull(validResult.get("brokenAtId"));

        first.setDetail("TAMPERED_DETAIL");
        Map<String, Object> brokenResult = auditLogService.verifyChain("QUAN_LY");
        assertEquals(false, brokenResult.get("valid"));
        assertEquals(1L, brokenResult.get("brokenAtId"));

        assertThrows(SecurityException.class, () -> auditLogService.getRecentLogs("SINH_VIEN"));
        assertThrows(SecurityException.class, () -> auditLogService.verifyChain("GIANG_VIEN"));
    }
}
