package com.soa.gateway.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.oauth2.server.resource.authentication.ReactiveJwtAuthenticationConverterAdapter;
import org.springframework.security.oauth2.server.resource.web.server.authentication.ServerBearerTokenAuthenticationConverter;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.reactive.CorsConfigurationSource;
import org.springframework.web.cors.reactive.UrlBasedCorsConfigurationSource;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

@Configuration
@EnableWebFluxSecurity
public class GatewaySecurityConfig {

    private static final Set<String> PUBLIC_POST = Set.of(
            "/api/v1/auth/login", "/api/v1/auth/verify-2fa", "/api/v1/auth/register",
            "/api/v1/auth/refresh", "/api/v1/auth/logout",
            "/api/v1/auth/quen-mat-khau", "/api/v1/auth/dat-lai-mat-khau"
    );

    @Bean
    public KeyResolver clientIpKeyResolver() {
        return exchange -> Mono.just(exchange.getRequest().getRemoteAddress() != null
                ? exchange.getRequest().getRemoteAddress().getAddress().getHostAddress()
                : "unknown");
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource(
            @Value("${app.cors.allowed-origin-patterns:http://localhost:*,http://127.0.0.1:*}") String patternsRaw) {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOriginPatterns(Arrays.stream(patternsRaw.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList());
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type", "X-Requested-With", "Accept", "Origin"));
        config.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    @Bean
    public SecurityWebFilterChain securityWebFilterChain(ServerHttpSecurity http, CorsConfigurationSource cors) {
        ServerBearerTokenAuthenticationConverter defaultBearer = new ServerBearerTokenAuthenticationConverter();
        JwtGrantedAuthoritiesConverter roleConverter = new JwtGrantedAuthoritiesConverter();
        roleConverter.setAuthoritiesClaimName("role");
        roleConverter.setAuthorityPrefix("ROLE_");
        JwtAuthenticationConverter jwtConverter = new JwtAuthenticationConverter();
        jwtConverter.setJwtGrantedAuthoritiesConverter(roleConverter);

        return http
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .cors(c -> c.configurationSource(cors))
                .httpBasic(ServerHttpSecurity.HttpBasicSpec::disable)
                .formLogin(ServerHttpSecurity.FormLoginSpec::disable)
                .authorizeExchange(this::configRoutes)
                .oauth2ResourceServer(o -> o
                        .bearerTokenConverter(ex -> {
                            String p = ex.getRequest().getURI().getPath();
                            boolean isPublicTemplateGet = HttpMethod.GET.equals(ex.getRequest().getMethod())
                                    && ("/api/v1/tai-lieu/bieu-mau".equals(p) || p.startsWith("/api/v1/tai-lieu/bieu-mau/"));
                            boolean skip = (PUBLIC_POST.contains(p) && !"/api/v1/auth/logout".equals(p))
                                    || "/api/v1/auth/.well-known/jwks.json".equals(p)
                                    || isPublicTemplateGet;
                            return skip ? Mono.empty() : defaultBearer.convert(ex);
                        })
                        .jwt(j -> j.jwtAuthenticationConverter(new ReactiveJwtAuthenticationConverterAdapter(jwtConverter)))
                        .authenticationEntryPoint((ex, e) -> writeJsonError(ex, HttpStatus.UNAUTHORIZED, "Token không hợp lệ hoặc đã hết hạn")))
                .exceptionHandling(e -> e
                        .authenticationEntryPoint((ex, err) -> writeJsonError(ex, HttpStatus.UNAUTHORIZED, "Vui lòng đăng nhập để truy cập hệ thống"))
                        .accessDeniedHandler((ex, err) -> writeJsonError(ex, HttpStatus.FORBIDDEN, "Bạn không có quyền thực hiện thao tác này")))
                .build();
    }

    private void configRoutes(ServerHttpSecurity.AuthorizeExchangeSpec ex) {
        ex.pathMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                .pathMatchers(HttpMethod.GET,
                        "/actuator/health", "/actuator/prometheus",
                        "/api/v1/auth/.well-known/jwks.json", "/api/v1/detai", "/api/v1/detai/tim-kiem",
                        "/api/v1/dot-nckh", "/api/v1/dot-nckh/hien-tai", "/api/v1/khoa",
                        "/api/v1/thong-ke/detai", "/api/v1/thong-ke/ti-le", "/api/v1/thong-ke/ket-qua",
                        "/api/v1/thong-ke/theo-khoa", "/api/v1/thong-ke/tien-do", "/api/v1/thong-ke/ti-do",
                        "/api/v1/tai-lieu/bieu-mau", "/api/v1/tai-lieu/bieu-mau/**", "/ws/chat/**").permitAll()
                .pathMatchers(HttpMethod.POST, "/api/v1/tai-lieu/bieu-mau", "/api/v1/tai-lieu/bieu-mau/**").hasRole("QUAN_LY")
                .pathMatchers(HttpMethod.DELETE, "/api/v1/tai-lieu/bieu-mau/**").hasRole("QUAN_LY")
                .pathMatchers(HttpMethod.POST, PUBLIC_POST.toArray(String[]::new)).permitAll()
                .pathMatchers("/api/v1/auth/accounts/**", "/api/v1/ai/reindex").hasRole("ADMIN")
                .pathMatchers("/api/v1/thong-ke/xuat/**").hasAnyRole("ADMIN", "QUAN_LY")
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
                .pathMatchers("/api/v1/detai/*/xet-duyet-thuyet-minh",
                        "/api/v1/detai/*/nghiem-thu", "/api/v1/detai/*/phan-cong-dai-dien").hasAnyRole("QUAN_LY", "GIANG_VIEN")
                .anyExchange().authenticated();
    }

    public static Mono<Void> writeJsonError(ServerWebExchange exchange, HttpStatusCode status, String message) {
        exchange.getResponse().setStatusCode(status);
        exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_JSON);
        String safeMsg = (message == null ? "" : message).replace("\"", "'");
        byte[] bytes = ("{\"success\":false,\"message\":\"" + safeMsg + "\",\"data\":null}").getBytes(StandardCharsets.UTF_8);
        DataBuffer buffer = exchange.getResponse().bufferFactory().wrap(bytes);
        return exchange.getResponse().writeWith(Mono.just(buffer));
    }
}
