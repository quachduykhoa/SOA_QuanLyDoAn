package com.soa.gateway.security;

import com.soa.common.security.HmacSigner;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Optional;

@Component
public class GatewayContextFilter implements GlobalFilter, Ordered {

    private static final String REVOKED_USER_PREFIX = "qnu:revoked:user:";
    private static final String ACTIVE_SESSION_PREFIX = "qnu:session:active:";
    private static final List<String> INTERNAL_HEADERS = List.of(
            "X-Auth-User",
            "X-Auth-Role",
            "X-Auth-Name",
            "X-Auth-Name-B64",
            "X-Auth-MaDinhDanh",
            "X-Auth-MaKhoa",
            "X-Gateway-Timestamp",
            "X-Gateway-Signature",
            "X-Internal-Timestamp",
            "X-Internal-Signature"
    );

    private final String internalSecret;
    private final ReactiveStringRedisTemplate redisTemplate;

    public GatewayContextFilter(
            @Value("${app.security.internal-secret:QNU_NCKH_Internal_ZeroTrust_HMAC_2026}") String internalSecret,
            @Autowired(required = false) ReactiveStringRedisTemplate redisTemplate) {
        this.internalSecret = internalSecret;
        this.redisTemplate = redisTemplate;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        HttpMethod method = request.getMethod();
        String path = request.getURI().getPath();
        if (HttpMethod.OPTIONS.equals(method)) {
            return chain.filter(exchange);
        }

        return ReactiveSecurityContextHolder.getContext()
                .map(ctx -> ctx.getAuthentication())
                .filter(JwtAuthenticationToken.class::isInstance)
                .cast(JwtAuthenticationToken.class)
                .map(auth -> Optional.of(auth.getToken()))
                .defaultIfEmpty(Optional.empty())
                .flatMap(optJwt -> optJwt
                        .map(jwt -> handleAuthenticated(exchange, chain, request, method, path, jwt))
                        .orElseGet(() -> chain.filter(exchange.mutate()
                                .request(signRequest(request, method, path, null))
                                .build())));
    }

    private Mono<Void> handleAuthenticated(ServerWebExchange exchange, GatewayFilterChain chain,
                                           ServerHttpRequest request, HttpMethod method, String path, Jwt jwt) {
        return checkRevocationReason(jwt).flatMap(reason -> {
            if (!reason.isEmpty()) {
                return GatewaySecurityConfig.writeJsonError(exchange, HttpStatus.UNAUTHORIZED, reason);
            }
            if (Boolean.TRUE.equals(jwt.getClaim("mustChangePassword"))
                    && !"/api/v1/auth/doi-mat-khau".equals(path)
                    && !"/api/v1/auth/logout".equals(path)) {
                return GatewaySecurityConfig.writeJsonError(exchange, HttpStatus.FORBIDDEN,
                        "Tài khoản đang dùng mật khẩu tạm — bắt buộc đổi mật khẩu lần đầu trước khi sử dụng hệ thống");
            }
            return chain.filter(exchange.mutate()
                    .request(signRequest(request, method, path, jwt))
                    .build());
        });
    }

    private Mono<String> checkRevocationReason(Jwt jwt) {
        if (redisTemplate == null || jwt.getSubject() == null) {
            return Mono.just("");
        }
        String subject = jwt.getSubject();
        String sid = jwt.getClaimAsString("sid");
        Number iatMsClaim = jwt.getClaim("iatMs");
        long tokenIssuedMs = iatMsClaim != null
                ? iatMsClaim.longValue()
                : (jwt.getIssuedAt() != null ? jwt.getIssuedAt().toEpochMilli() : 0L);

        return checkUserRevoked(subject, tokenIssuedMs)
                .flatMap(revokedMsg -> !revokedMsg.isEmpty() ? Mono.just(revokedMsg) : checkActiveSession(subject, sid));
    }

    private Mono<String> checkUserRevoked(String subject, long tokenIssuedMs) {
        return redisTemplate.opsForValue().get(REVOKED_USER_PREFIX + subject)
                .timeout(Duration.ofMillis(500))
                .map(val -> {
                    try {
                        return tokenIssuedMs <= Long.parseLong(val)
                                ? "Phiên đăng nhập đã bị thu hồi hoặc tài khoản đã bị khóa" : "";
                    } catch (NumberFormatException ex) {
                        return "";
                    }
                })
                .defaultIfEmpty("")
                .onErrorReturn("");
    }

    private Mono<String> checkActiveSession(String subject, String sid) {
        if (sid == null || sid.isBlank()) {
            return Mono.just("");
        }
        return redisTemplate.opsForValue().get(ACTIVE_SESSION_PREFIX + subject)
                .timeout(Duration.ofMillis(500))
                .map(activeSid -> !activeSid.equals(sid)
                        ? "Tài khoản đã được đăng nhập trên thiết bị khác — phiên này đã bị đăng xuất" : "")
                .defaultIfEmpty("")
                .onErrorReturn("");
    }

    private ServerHttpRequest signRequest(ServerHttpRequest request, HttpMethod method, String path, Jwt jwt) {
        String ts = String.valueOf(Instant.now().getEpochSecond());
        String methodName = method != null ? method.name() : "GET";
        ServerHttpRequest.Builder builder = stripInternalHeaders(request);

        if (jwt == null) {
            String sig = HmacSigner.signGateway(internalSecret, methodName, path, "", "", "", "", ts);
            return builder.header("X-Gateway-Timestamp", ts).header("X-Gateway-Signature", sig).build();
        }
        return addUserHeaders(builder, methodName, path, ts, jwt).build();
    }

    private ServerHttpRequest.Builder stripInternalHeaders(ServerHttpRequest request) {
        return request.mutate().headers(h -> INTERNAL_HEADERS.forEach(h::remove));
    }

    private ServerHttpRequest.Builder addUserHeaders(ServerHttpRequest.Builder builder,
                                                     String methodName, String path, String ts, Jwt jwt) {
        String user = safe(jwt.getSubject());
        String role = safe(jwt.getClaimAsString("role"));
        String name = safe(jwt.getClaimAsString("name"));
        String maSv = safe(jwt.getClaimAsString("maSv"));
        String maKhoa = safe(jwt.getClaimAsString("maKhoa"));
        String sig = HmacSigner.signGateway(internalSecret, methodName, path, user, role, maSv, maKhoa, ts);

        return builder
                .header("X-Auth-User", user)
                .header("X-Auth-Role", role)
                .header("X-Auth-Name", URLEncoder.encode(name, StandardCharsets.UTF_8))
                .header("X-Auth-Name-B64", Base64.getEncoder().encodeToString(name.getBytes(StandardCharsets.UTF_8)))
                .header("X-Auth-MaDinhDanh", maSv)
                .header("X-Auth-MaKhoa", maKhoa)
                .header("X-Gateway-Timestamp", ts)
                .header("X-Gateway-Signature", sig);
    }

    private String safe(String v) {
        return v != null ? v : "";
    }

    @Override
    public int getOrder() {
        return -1;
    }
}
