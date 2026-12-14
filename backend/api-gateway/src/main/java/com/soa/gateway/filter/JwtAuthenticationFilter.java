package com.soa.gateway.filter;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.net.URLEncoder;
import java.util.Base64;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * GlobalFilter xác thực JWT, kiểm tra phân quyền RBAC, giới hạn tần suất gọi Auth (Rate Limit)
 * và chuyển tiếp header danh tính đáng tin cậy xuống các microservice.
 */
@Component
public class JwtAuthenticationFilter implements GlobalFilter, Ordered {

    private static final Set<String> ADMIN_ROLES = Set.of("ADMIN", "QUAN_LY");
    private static final Set<String> STAFF_ROLES = Set.of("ADMIN", "QUAN_LY", "GIANG_VIEN");
    private static final int AUTH_RATE_LIMIT = 15;
    private static final long WINDOW_MS = 60_000L;

    private final Map<String, long[]> authRateBuckets = new ConcurrentHashMap<>();

    @Value("${app.jwt.secret}")
    private String jwtSecret;

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();
        HttpMethod method = request.getMethod();

        if (HttpMethod.OPTIONS.equals(method)) {
            return chain.filter(exchange);
        }

        if (isRateLimitedAuthPath(path) && isRateExceeded(extractClientIp(request))) {
            return errorResponse(exchange, HttpStatus.TOO_MANY_REQUESTS, "Quá nhiều yêu cầu, vui lòng thử lại sau 1 phút");
        }

        String token = extractToken(request);
        boolean publicEndpoint = isPublicEndpoint(path, method);

        if (token == null) {
            if (publicEndpoint) {
                ServerHttpRequest sanitized = stripIdentityHeaders(request).build();
                return chain.filter(exchange.mutate().request(sanitized).build());
            }
            return errorResponse(exchange, HttpStatus.UNAUTHORIZED, "Thiếu token xác thực");
        }

        Claims claims;
        try {
            SecretKey key = Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));
            claims = Jwts.parser()
                    .verifyWith(key)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
        } catch (Exception e) {
            if (publicEndpoint) {
                ServerHttpRequest sanitized = stripIdentityHeaders(request).build();
                return chain.filter(exchange.mutate().request(sanitized).build());
            }
            return errorResponse(exchange, HttpStatus.UNAUTHORIZED, "Token không hợp lệ hoặc đã hết hạn");
        }

        String role = safeStr(claims.get("role", String.class));
        if (!publicEndpoint && !isAuthorized(path, method, role)) {
            return errorResponse(exchange, HttpStatus.FORBIDDEN, "Bạn không có quyền thực hiện thao tác này");
        }

        String name = safeStr(claims.get("name", String.class));
        String nameB64 = Base64.getEncoder().encodeToString(name.getBytes(StandardCharsets.UTF_8));
        String nameEncoded = URLEncoder.encode(name, StandardCharsets.UTF_8).replace("+", "%20");

        ServerHttpRequest mutatedRequest = stripIdentityHeaders(request)
                .header("X-Auth-User", safeStr(claims.getSubject()))
                .header("X-Auth-Role", role)
                .header("X-Auth-MaDinhDanh", safeStr(claims.get("maSv", String.class)))
                .header("X-Auth-Name", nameEncoded)
                .header("X-Auth-Name-B64", nameB64)
                .build();

        return chain.filter(exchange.mutate().request(mutatedRequest).build());
    }

    private ServerHttpRequest.Builder stripIdentityHeaders(ServerHttpRequest request) {
        return request.mutate().headers(headers -> {
            headers.remove("X-Auth-User");
            headers.remove("X-Auth-Role");
            headers.remove("X-Auth-MaDinhDanh");
            headers.remove("X-Auth-Name");
            headers.remove("X-Auth-Name-B64");
        });
    }

    private String extractToken(ServerHttpRequest request) {
        String authHeader = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            String token = authHeader.substring(7).trim();
            if (!token.isEmpty()) {
                return token;
            }
        }
        String queryToken = request.getQueryParams().getFirst("token");
        if (queryToken != null && !queryToken.isBlank()) {
            return queryToken.trim();
        }
        return null;
    }

    private boolean isRateLimitedAuthPath(String path) {
        return "/api/v1/auth/login".equals(path) || "/api/v1/auth/quen-mat-khau".equals(path);
    }

    private boolean isRateExceeded(String clientIp) {
        long now = System.currentTimeMillis();
        long[] bucket = authRateBuckets.compute(clientIp, (k, v) -> {
            if (v == null || now - v[0] >= WINDOW_MS) {
                return new long[]{now, 1L};
            }
            v[1]++;
            return v;
        });
        return bucket[1] > AUTH_RATE_LIMIT;
    }

    private String extractClientIp(ServerHttpRequest request) {
        String forwarded = request.getHeaders().getFirst("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddress() != null ? request.getRemoteAddress().getAddress().getHostAddress() : "unknown";
    }

    private boolean isPublicEndpoint(String path, HttpMethod method) {
        if (path.startsWith("/api/v1/auth/") || path.startsWith("/actuator/")) {
            return true;
        }
        if ("/api/v1/ai/semantic-search".equals(path) && HttpMethod.POST.equals(method)) {
            return true;
        }
        if (!HttpMethod.GET.equals(method)) {
            return false;
        }
        return !path.startsWith("/api/v1/thong-bao")
                && !path.startsWith("/api/v1/cong-viec")
                && !path.startsWith("/api/v1/chat")
                && !path.startsWith("/ws/chat")
                && !path.startsWith("/api/v1/ai/tom-tat");
    }

    private boolean isAuthorized(String path, HttpMethod method, String role) {
        if (path.startsWith("/api/v1/sinhvien") || path.startsWith("/api/v1/giangvien")
                || path.startsWith("/api/v1/khoa") || path.startsWith("/api/v1/lop")) {
            return ADMIN_ROLES.contains(role);
        }
        if (path.startsWith("/api/v1/hoi-dong")) {
            return ADMIN_ROLES.contains(role);
        }
        if (path.startsWith("/api/v1/dot-nckh")) {
            return ADMIN_ROLES.contains(role);
        }
        if (path.startsWith("/api/v1/diem")) {
            return STAFF_ROLES.contains(role);
        }
        if (path.startsWith("/api/v1/thong-bao/gui")) {
            return STAFF_ROLES.contains(role);
        }
        if (path.startsWith("/api/v1/detai/")) {
            if ((path.endsWith("/duyet") && !path.contains("/dang-ky/"))
                    || path.endsWith("/gia-han")
                    || path.endsWith("/nghiem-thu")
                    || path.endsWith("/phan-cong-dai-dien")) {
                return STAFF_ROLES.contains(role);
            }
        }
        return true;
    }

    private String safeStr(String value) {
        return value != null ? value : "";
    }

    private Mono<Void> errorResponse(ServerWebExchange exchange, HttpStatus status, String message) {
        exchange.getResponse().setStatusCode(status);
        exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_JSON);
        String body = "{\"success\":false,\"message\":\"" + message + "\"}";
        DataBuffer buffer = exchange.getResponse().bufferFactory().wrap(body.getBytes(StandardCharsets.UTF_8));
        return exchange.getResponse().writeWith(Mono.just(buffer));
    }

    @Override
    public int getOrder() {
        return -1;
    }
}
