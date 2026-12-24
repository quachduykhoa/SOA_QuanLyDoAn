package com.soa.common.security;

import com.soa.common.exception.FeignGlobalExceptionHandler;
import feign.RequestInterceptor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;

import java.net.URI;
import java.time.Instant;

@AutoConfiguration
@ConditionalOnClass(name = {"feign.RequestInterceptor", "feign.RequestTemplate"})
public class FeignHmacSignerAutoConfiguration {

    @Bean
    public RequestInterceptor internalFeignSigner(
            @Value("${app.security.internal-secret:QNU_NCKH_Internal_ZeroTrust_HMAC_2026}") String internalSecret) {
        return template -> {
            String ts = String.valueOf(Instant.now().getEpochSecond());
            String path = extractPath(template.url());
            String sig = HmacSigner.signInternal(internalSecret, template.method(), path, ts);
            template.header("X-Internal-Timestamp", ts);
            template.header("X-Internal-Signature", sig);
        };
    }

    @Bean
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    public FeignGlobalExceptionHandler feignGlobalExceptionHandler() {
        return new FeignGlobalExceptionHandler();
    }

    private String extractPath(String rawUrl) {
        if (rawUrl == null || rawUrl.isBlank()) return "/";
        if (rawUrl.startsWith("http://") || rawUrl.startsWith("https://")) {
            String p = URI.create(rawUrl).getPath();
            return p != null ? p : "/";
        }
        int q = rawUrl.indexOf('?');
        return q >= 0 ? rawUrl.substring(0, q) : rawUrl;
    }
}
