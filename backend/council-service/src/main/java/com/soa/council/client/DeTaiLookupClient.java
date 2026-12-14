package com.soa.council.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;

import java.util.Optional;

@Component
public class DeTaiLookupClient {

    private static final Logger log = LoggerFactory.getLogger(DeTaiLookupClient.class);

    public record TopicSummary(String maDeTai, String tenDeTai, String trangThai, String maGvhd, String maDot) {
        public TopicSummary(String maDeTai, String tenDeTai, String trangThai, String maGvhd) {
            this(maDeTai, tenDeTai, trangThai, maGvhd, "");
        }
    }

    private final RestTemplate restTemplate = new RestTemplate();
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final String deTaiBaseUrl;

    public DeTaiLookupClient(@Value("${DETAI_SERVICE_URL:http://localhost:8082}") String deTaiBaseUrl) {
        this.deTaiBaseUrl = deTaiBaseUrl;
    }

    public Optional<TopicSummary> getTopicSummary(String maDeTai) {
        try {
            String url = deTaiBaseUrl + "/api/v1/detai/" + maDeTai;
            String raw = restTemplate.getForObject(url, String.class);
            if (raw == null || raw.isBlank()) {
                return Optional.empty();
            }
            JsonNode data = objectMapper.readTree(raw).path("data");
            if (data.isMissingNode() || data.isNull()) {
                return Optional.empty();
            }
            return Optional.of(new TopicSummary(
                    data.path("maDeTai").asText(""),
                    data.path("tenDeTai").asText(""),
                    data.path("trangThai").asText(""),
                    data.path("maGvhd").asText(""),
                    data.path("maDot").asText("")
            ));
        } catch (HttpClientErrorException.NotFound e) {
            return Optional.empty();
        } catch (Exception e) {
            log.warn("Không thể kiểm tra đề tài {} từ detai-service: {}", maDeTai, e.getMessage());
            throw new IllegalStateException("Không thể kết nối đến dịch vụ đề tài để xác thực trạng thái đề tài.", e);
        }
    }

    public Optional<String> getActiveCycleCode() {
        try {
            String url = deTaiBaseUrl + "/api/v1/dot-nckh/hien-tai";
            String raw = restTemplate.getForObject(url, String.class);
            if (raw == null || raw.isBlank()) {
                return Optional.empty();
            }
            JsonNode data = objectMapper.readTree(raw).path("data");
            if (data.isMissingNode() || data.isNull()) {
                return Optional.empty();
            }
            String maDot = data.path("maDot").asText("");
            return maDot.isBlank() ? Optional.empty() : Optional.of(maDot);
        } catch (Exception e) {
            log.debug("Không thể lấy Đợt NCKH hiện tại: {}", e.getMessage());
            return Optional.empty();
        }
    }

    public Optional<String> getCycleStatus(String maDot) {
        if (maDot == null || maDot.isBlank()) {
            return Optional.empty();
        }
        try {
            String url = deTaiBaseUrl + "/api/v1/dot-nckh/" + maDot;
            String raw = restTemplate.getForObject(url, String.class);
            if (raw == null || raw.isBlank()) {
                return Optional.empty();
            }
            JsonNode data = objectMapper.readTree(raw).path("data");
            if (data.isMissingNode() || data.isNull()) {
                return Optional.empty();
            }
            String st = data.path("trangThai").asText("");
            return st.isBlank() ? Optional.empty() : Optional.of(st);
        } catch (Exception e) {
            log.debug("Không thể lấy trạng thái Đợt {}: {}", maDot, e.getMessage());
            return Optional.empty();
        }
    }
}
