package com.soa.gateway.security;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.oauth2.server.resource.authentication.ReactiveJwtAuthenticationConverterAdapter;
import org.springframework.security.oauth2.server.resource.web.server.authentication.ServerBearerTokenAuthenticationConverter;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.header.ReferrerPolicyServerHttpHeadersWriter;
import org.springframework.security.web.server.header.XFrameOptionsServerHttpHeadersWriter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.reactive.CorsConfigurationSource;
import org.springframework.web.cors.reactive.UrlBasedCorsConfigurationSource;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Configuration
@EnableWebFluxSecurity
public class GatewaySecurityConfig {

    private static final ObjectMapper ERROR_MAPPER = new ObjectMapper();

    private static final Set<String> SKIP_BEARER_PATHS = Set.of(
            "/api/v1/auth/login",
            "/api/v1/auth/verify-2fa",
            "/api/v1/auth/register",
            "/api/v1/auth/refresh",
            "/api/v1/auth/quen-mat-khau",
            "/api/v1/auth/dat-lai-mat-khau",
            "/api/v1/auth/.well-known/jwks.json"
    );

    @Bean
    public KeyResolver clientIpKeyResolver(
            @Value("${app.security.trust-proxy-headers:false}") boolean trustProxyHeaders) {
        return exchange -> {
            if (trustProxyHeaders) {
                String forwarded = exchange.getRequest().getHeaders().getFirst("X-Forwarded-For");
                if (forwarded != null && !forwarded.isBlank()) {
                    return Mono.just(forwarded.split(",")[0].trim());
                }
            }
            String ip = exchange.getRequest().getRemoteAddress() != null
                    ? exchange.getRequest().getRemoteAddress().getAddress().getHostAddress()
                    : "unknown";
            return Mono.just(ip);
        };
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource(
            @Value("${app.cors.allowed-origin-patterns:http://localhost:*,http://127.0.0.1:*}") String patternsRaw) {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOriginPatterns(Arrays.stream(patternsRaw.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList());
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type", "X-Requested-With", "Accept", "Origin"));
        config.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    @Bean
    public SecurityWebFilterChain securityWebFilterChain(ServerHttpSecurity http, CorsConfigurationSource corsConfigurationSource) {
        ServerBearerTokenAuthenticationConverter defaultBearer = new ServerBearerTokenAuthenticationConverter();
        JwtGrantedAuthoritiesConverter authoritiesConverter = new JwtGrantedAuthoritiesConverter();
        authoritiesConverter.setAuthoritiesClaimName("role");
        authoritiesConverter.setAuthorityPrefix("ROLE_");
        JwtAuthenticationConverter jwtConverter = new JwtAuthenticationConverter();
        jwtConverter.setJwtGrantedAuthoritiesConverter(authoritiesConverter);

        return http
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .cors(cors -> cors.configurationSource(corsConfigurationSource))
                .httpBasic(ServerHttpSecurity.HttpBasicSpec::disable)
                .formLogin(ServerHttpSecurity.FormLoginSpec::disable)
                .headers(h -> h
                        .contentTypeOptions(Customizer.withDefaults())
                        .frameOptions(f -> f.mode(XFrameOptionsServerHttpHeadersWriter.Mode.DENY))
                        .referrerPolicy(r -> r.policy(ReferrerPolicyServerHttpHeadersWriter.ReferrerPolicy.NO_REFERRER))
                        .hsts(hsts -> hsts.includeSubdomains(true).maxAge(Duration.ofDays(365))))
                .authorizeExchange(this::configRoutes)
                .oauth2ResourceServer(oauth2 -> oauth2
                        .bearerTokenConverter(exchange -> {
                            String path = exchange.getRequest().getURI().getPath();
                            if (SKIP_BEARER_PATHS.contains(path) || path.startsWith("/api/v1/tai-lieu/bieu-mau/")) {
                                return Mono.empty();
                            }
                            return defaultBearer.convert(exchange);
                        })
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(new ReactiveJwtAuthenticationConverterAdapter(jwtConverter)))
                        .authenticationEntryPoint((exchange, ex) ->
                                writeJsonError(exchange, HttpStatus.UNAUTHORIZED, "Token không hợp lệ hoặc đã hết hạn")))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((exchange, e) ->
                                writeJsonError(exchange, HttpStatus.UNAUTHORIZED, "Vui lòng đăng nhập để truy cập hệ thống"))
                        .accessDeniedHandler((exchange, e) ->
                                writeJsonError(exchange, HttpStatus.FORBIDDEN, "Bạn không có quyền thực hiện thao tác này")))
                .build();
    }

    private void configRoutes(ServerHttpSecurity.AuthorizeExchangeSpec ex) {
        ex
                .pathMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                .pathMatchers(HttpMethod.GET,
                        "/api/v1/auth/.well-known/jwks.json",
                        "/api/v1/detai",
                        "/api/v1/detai/tim-kiem",
                        "/api/v1/dot-nckh",
                        "/api/v1/dot-nckh/hien-tai",
                        "/api/v1/khoa",
                        "/api/v1/thong-ke/detai",
                        "/api/v1/thong-ke/ti-le",
                        "/api/v1/thong-ke/ket-qua",
                        "/api/v1/thong-ke/theo-khoa",
                        "/api/v1/tai-lieu/bieu-mau/**",
                        "/ws/chat/**"
                ).permitAll()
                .pathMatchers(HttpMethod.POST,
                        "/api/v1/auth/login",
                        "/api/v1/auth/verify-2fa",
                        "/api/v1/auth/register",
                        "/api/v1/auth/refresh",
                        "/api/v1/auth/logout",
                        "/api/v1/auth/quen-mat-khau",
                        "/api/v1/auth/dat-lai-mat-khau"
                ).permitAll()

                .pathMatchers("/api/v1/auth/accounts/**", "/api/v1/ai/reindex").hasRole("ADMIN")
                .pathMatchers("/api/v1/audit-log/**", "/api/v1/thong-ke/xuat/**").hasAnyRole("ADMIN", "QUAN_LY")

                .pathMatchers(HttpMethod.GET, "/api/v1/sinhvien/**").hasAnyRole("ADMIN", "QUAN_LY", "GIANG_VIEN")
                .pathMatchers("/api/v1/sinhvien/**").hasRole("ADMIN")
                .pathMatchers(HttpMethod.GET, "/api/v1/giangvien/**", "/api/v1/khoa/**", "/api/v1/lop/**").authenticated()
                .pathMatchers("/api/v1/giangvien/**", "/api/v1/khoa/**", "/api/v1/lop/**").hasRole("ADMIN")

                .pathMatchers(HttpMethod.GET, "/api/v1/dot-nckh/**", "/api/v1/hoi-dong/**").authenticated()
                .pathMatchers("/api/v1/dot-nckh/**", "/api/v1/hoi-dong/**").hasRole("QUAN_LY")

                .pathMatchers(HttpMethod.GET, "/api/v1/diem/**").authenticated()
                .pathMatchers("/api/v1/diem/**").hasRole("GIANG_VIEN")

                .pathMatchers("/api/v1/thong-bao/gui/**").hasAnyRole("ADMIN", "QUAN_LY", "GIANG_VIEN")

                .pathMatchers(HttpMethod.POST, "/api/v1/detai").hasAnyRole("QUAN_LY", "GIANG_VIEN", "SINH_VIEN")
                .pathMatchers("/api/v1/detai/*/gia-han").hasRole("QUAN_LY")
                .pathMatchers(
                        "/api/v1/detai/*/duyet",
                        "/api/v1/detai/*/xet-duyet-thuyet-minh",
                        "/api/v1/detai/*/nghiem-thu",
                        "/api/v1/detai/*/phan-cong-dai-dien"
                ).hasAnyRole("QUAN_LY", "GIANG_VIEN")

                .anyExchange().authenticated();
    }

    public static Mono<Void> writeJsonError(ServerWebExchange exchange, HttpStatusCode status, String message) {
        exchange.getResponse().setStatusCode(status);
        exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_JSON);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("success", false);
        payload.put("message", message == null ? "" : message);
        payload.put("data", null);
        byte[] bytes;
        try {
            bytes = ERROR_MAPPER.writeValueAsBytes(payload);
        } catch (JsonProcessingException e) {
            bytes = "{\"success\":false,\"message\":\"Internal error\",\"data\":null}".getBytes(StandardCharsets.UTF_8);
        }
        DataBuffer buffer = exchange.getResponse().bufferFactory().wrap(bytes);
        return exchange.getResponse().writeWith(Mono.just(buffer));
    }
}
