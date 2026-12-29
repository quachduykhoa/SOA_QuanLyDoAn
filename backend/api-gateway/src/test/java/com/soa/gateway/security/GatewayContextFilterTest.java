package com.soa.gateway.security;

import com.soa.common.security.HmacSigner;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.data.redis.core.ReactiveValueOperations;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class GatewayContextFilterTest {

    private static final String SECRET = "test-gateway-hmac-secret";

    @Test
    void anonymousRequest_stripsSpoofedAuthHeadersAndSignsHmac() {
        GatewayContextFilter filter = new GatewayContextFilter(SECRET, null);
        MockServerHttpRequest req = MockServerHttpRequest.get("/api/v1/khoa")
                .header("X-Auth-Role", "ADMIN")
                .header("X-Auth-User", "spoofed")
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(req);
        AtomicReference<ServerWebExchange> forwarded = new AtomicReference<>();
        GatewayFilterChain chain = ex -> {
            forwarded.set(ex);
            return Mono.empty();
        };

        filter.filter(exchange, chain).block();

        assertNotNull(forwarded.get());
        var headers = forwarded.get().getRequest().getHeaders();
        assertNull(headers.getFirst("X-Auth-Role"));
        assertNull(headers.getFirst("X-Auth-User"));
        String ts = headers.getFirst("X-Gateway-Timestamp");
        String sig = headers.getFirst("X-Gateway-Signature");
        assertNotNull(ts);
        assertEquals(HmacSigner.signGateway(SECRET, "GET", "/api/v1/khoa", "", "", "", "", ts), sig);
    }

    @Test
    void authenticatedRequest_forwardsVerifiedJwtClaimsAndHmac() {
        GatewayContextFilter filter = new GatewayContextFilter(SECRET, null);
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/detai").build());
        Jwt jwt = Jwt.withTokenValue("tok")
                .header("alg", "RS256")
                .subject("sv001")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(900))
                .claim("role", "SINH_VIEN")
                .claim("name", "Nguyễn Văn A")
                .claim("maSv", "SV001")
                .claim("maKhoa", "CNTT")
                .build();
        JwtAuthenticationToken auth = new JwtAuthenticationToken(jwt, List.of());

        AtomicReference<ServerWebExchange> forwarded = new AtomicReference<>();
        GatewayFilterChain chain = ex -> {
            forwarded.set(ex);
            return Mono.empty();
        };

        filter.filter(exchange, chain)
                .contextWrite(ReactiveSecurityContextHolder.withAuthentication(auth))
                .block();

        assertNotNull(forwarded.get());
        var headers = forwarded.get().getRequest().getHeaders();
        assertEquals("sv001", headers.getFirst("X-Auth-User"));
        assertEquals("SINH_VIEN", headers.getFirst("X-Auth-Role"));
        assertEquals("SV001", headers.getFirst("X-Auth-MaDinhDanh"));
        String ts = headers.getFirst("X-Gateway-Timestamp");
        String sig = headers.getFirst("X-Gateway-Signature");
        assertEquals(HmacSigner.signGateway(SECRET, "GET", "/api/v1/detai",
                "sv001", "SINH_VIEN", "SV001", "CNTT", ts), sig);
    }

    @Test
    @SuppressWarnings("unchecked")
    void revokedToken_returnsUnauthorized401() {
        ReactiveStringRedisTemplate redis = mock(ReactiveStringRedisTemplate.class);
        ReactiveValueOperations<String, String> ops = mock(ReactiveValueOperations.class);
        when(redis.opsForValue()).thenReturn(ops);
        long nowMs = System.currentTimeMillis();
        when(ops.get(anyString())).thenReturn(Mono.just(String.valueOf(nowMs + 1000)));

        GatewayContextFilter filter = new GatewayContextFilter(SECRET, redis);
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/detai").build());
        Jwt jwt = Jwt.withTokenValue("tok")
                .header("alg", "RS256")
                .subject("sv001")
                .issuedAt(Instant.ofEpochMilli(nowMs))
                .expiresAt(Instant.now().plusSeconds(900))
                .claim("iatMs", nowMs)
                .claim("role", "SINH_VIEN")
                .build();
        JwtAuthenticationToken auth = new JwtAuthenticationToken(jwt, List.of());

        filter.filter(exchange, ex -> Mono.empty())
                .contextWrite(ReactiveSecurityContextHolder.withAuthentication(auth))
                .block();

        assertEquals(HttpStatus.UNAUTHORIZED, exchange.getResponse().getStatusCode());
    }
}
