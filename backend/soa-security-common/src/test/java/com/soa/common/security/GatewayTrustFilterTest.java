package com.soa.common.security;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class GatewayTrustFilterTest {

    private static final String SECRET = "test-internal-secret-2026";

    @Test
    void rejectsSpoofedRoleHeaderWithoutSignature() throws Exception {
        GatewayTrustFilter filter = new GatewayTrustFilter(SECRET, true);
        MockHttpServletRequest req = new MockHttpServletRequest("POST", "/api/v1/detai/DT01/duyet");
        req.addHeader("X-Auth-Role", "ADMIN");
        MockHttpServletResponse res = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(req, res, chain);

        assertEquals(401, res.getStatus());
        verifyNoInteractions(chain);
    }

    @Test
    void allowsValidGatewaySignedRequest() throws Exception {
        GatewayTrustFilter filter = new GatewayTrustFilter(SECRET, true);
        String ts = String.valueOf(Instant.now().getEpochSecond());
        String sig = HmacSigner.signGateway(SECRET, "POST", "/api/v1/detai/DT01/duyet",
                "quanly", "QUAN_LY", "QL01", "CNTT", ts);

        MockHttpServletRequest req = new MockHttpServletRequest("POST", "/api/v1/detai/DT01/duyet");
        req.addHeader("X-Auth-User", "quanly");
        req.addHeader("X-Auth-Role", "QUAN_LY");
        req.addHeader("X-Auth-MaDinhDanh", "QL01");
        req.addHeader("X-Auth-MaKhoa", "CNTT");
        req.addHeader("X-Gateway-Timestamp", ts);
        req.addHeader("X-Gateway-Signature", sig);
        MockHttpServletResponse res = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(req, res, chain);

        assertEquals(200, res.getStatus());
        verify(chain).doFilter(req, res);
    }

    @Test
    void rejectsExpiredTimestampReplayAttack() throws Exception {
        GatewayTrustFilter filter = new GatewayTrustFilter(SECRET, true);
        String oldTs = String.valueOf(Instant.now().getEpochSecond() - 120);
        String sig = HmacSigner.signInternal(SECRET, "GET", "/api/v1/detai", oldTs);

        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/v1/detai");
        req.addHeader("X-Internal-Timestamp", oldTs);
        req.addHeader("X-Internal-Signature", sig);
        MockHttpServletResponse res = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(req, res, chain);

        assertEquals(401, res.getStatus());
        verifyNoInteractions(chain);
    }
}
