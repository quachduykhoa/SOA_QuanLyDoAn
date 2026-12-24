package com.soa.council.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.soa.common.security.HmacSigner;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.time.Instant;

@Component
public class StorageLookupClient {

    private static final Logger log = LoggerFactory.getLogger(StorageLookupClient.class);

    public record DocumentStatus(boolean hasThuyetMinh, boolean hasBaoCaoTienDo, boolean hasBaoCaoNghiemThu) {}

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final String storageBaseUrl;
    private final String internalSecret;

    public StorageLookupClient(
            @Value("${STORAGE_SERVICE_URL:http://localhost:8088}") String storageBaseUrl,
            @Value("${app.security.internal-secret:QNU_NCKH_Internal_ZeroTrust_HMAC_2026}") String internalSecret) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(2000);
        factory.setReadTimeout(5000);
        this.restTemplate = new RestTemplate(factory);
        this.storageBaseUrl = storageBaseUrl;
        this.internalSecret = internalSecret;
    }

    public DocumentStatus getDocumentStatus(String maDeTai) {
        try {
            String path = "/api/v1/tai-lieu/trang-thai-ho-so/" + maDeTai;
            String ts = String.valueOf(Instant.now().getEpochSecond());
            String sig = HmacSigner.signInternal(internalSecret, "GET", path, ts);
            HttpHeaders headers = new HttpHeaders();
            headers.set("X-Internal-Timestamp", ts);
            headers.set("X-Internal-Signature", sig);
            String raw = restTemplate.exchange(storageBaseUrl + path, HttpMethod.GET, new HttpEntity<>(headers), String.class).getBody();
            if (raw == null || raw.isBlank()) {
                return new DocumentStatus(false, false, false);
            }
            JsonNode data = objectMapper.readTree(raw).path("data");
            return new DocumentStatus(
                    data.path("hasThuyetMinh").asBoolean(false),
                    data.path("hasBaoCaoTienDo").asBoolean(false),
                    data.path("hasBaoCaoNghiemThu").asBoolean(false)
            );
        } catch (Exception e) {
            log.warn("Không thể kiểm tra hồ sơ tài liệu của đề tài {} từ storage-service: {}", maDeTai, e.getMessage());
            throw new IllegalStateException("Không thể kết nối đến dịch vụ tài liệu để kiểm tra bản thuyết minh / báo cáo hoàn thành.", e);
        }
    }
}
