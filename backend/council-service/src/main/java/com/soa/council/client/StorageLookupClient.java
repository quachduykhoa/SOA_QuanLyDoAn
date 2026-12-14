package com.soa.council.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

@Component
public class StorageLookupClient {

    private static final Logger log = LoggerFactory.getLogger(StorageLookupClient.class);

    public record DocumentStatus(boolean hasThuyetMinh, boolean hasBaoCaoTienDo, boolean hasBaoCaoNghiemThu) {}

    private final RestTemplate restTemplate = new RestTemplate();
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final String storageBaseUrl;

    public StorageLookupClient(@Value("${STORAGE_SERVICE_URL:http://localhost:8088}") String storageBaseUrl) {
        this.storageBaseUrl = storageBaseUrl;
    }

    public DocumentStatus getDocumentStatus(String maDeTai) {
        try {
            String url = storageBaseUrl + "/api/v1/tai-lieu/trang-thai-ho-so/" + maDeTai;
            String raw = restTemplate.getForObject(url, String.class);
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
