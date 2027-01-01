package com.soa.common.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

@Order(Ordered.HIGHEST_PRECEDENCE)
public class GatewayTrustFilter extends OncePerRequestFilter {

    private final String internalSecret;
    private final boolean enforceZeroTrust;

    public GatewayTrustFilter(String internalSecret, boolean enforceZeroTrust) {
        this.internalSecret = internalSecret;
        this.enforceZeroTrust = enforceZeroTrust;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        if (!enforceZeroTrust) {
            chain.doFilter(req, res);
            return;
        }
        String path = req.getRequestURI();
        if ("OPTIONS".equalsIgnoreCase(req.getMethod())
                || "/api/v1/auth/.well-known/jwks.json".equals(path)
                || "/actuator/health".equals(path)
                || path.startsWith("/actuator/health/")
                || "/actuator/prometheus".equals(path)) {
            chain.doFilter(req, res);
            return;
        }

        if (isValidGatewayRequest(req, path) || isValidInternalRequest(req, path)) {
            chain.doFilter(req, res);
            return;
        }

        res.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        res.setContentType(MediaType.APPLICATION_JSON_VALUE);
        res.setCharacterEncoding(StandardCharsets.UTF_8.name());
        res.getWriter().write("{\"success\":false,\"message\":\"Truy cập bị từ chối: thiếu chữ ký xác thực Zero-Trust từ API Gateway\",\"data\":null}");
    }

    private boolean isValidGatewayRequest(HttpServletRequest req, String path) {
        String ts = req.getHeader("X-Gateway-Timestamp");
        String sig = req.getHeader("X-Gateway-Signature");
        if (!HmacSigner.isTimestampFresh(ts) || sig == null) return false;
        String expected = HmacSigner.signGateway(
                internalSecret, req.getMethod(), path,
                req.getHeader("X-Auth-User"),
                req.getHeader("X-Auth-Role"),
                req.getHeader("X-Auth-MaDinhDanh"),
                req.getHeader("X-Auth-MaKhoa"),
                ts);
        return HmacSigner.constantTimeEquals(expected, sig);
    }

    private boolean isValidInternalRequest(HttpServletRequest req, String path) {
        String ts = req.getHeader("X-Internal-Timestamp");
        String sig = req.getHeader("X-Internal-Signature");
        if (!HmacSigner.isTimestampFresh(ts) || sig == null) return false;
        String expected = HmacSigner.signInternal(internalSecret, req.getMethod(), path, ts);
        return HmacSigner.constantTimeEquals(expected, sig);
    }
}
