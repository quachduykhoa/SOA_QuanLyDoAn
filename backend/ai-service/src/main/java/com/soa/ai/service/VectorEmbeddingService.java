package com.soa.ai.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.soa.common.util.TextNormalizer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.*;

@Service
public class VectorEmbeddingService {

    private static final Logger log = LoggerFactory.getLogger(VectorEmbeddingService.class);
    private static final int LOCAL_DIM = 256;
    private static final int GEMINI_DIM = 768;
    private static final String GEMINI_EMBED_URL =
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-embedding-001:embedContent";

    private static final Map<String, List<String>> SYNONYM_GROUPS = Map.ofEntries(
            Map.entry("ai", List.of("ai", "tri tue nhan tao", "artificial intelligence", "hoc may", "machine learning", "hoc sau", "deep learning", "cnn", "neural", "no ron")),
            Map.entry("iot", List.of("iot", "internet of things", "cam bien", "sensor", "esp32", "arduino", "thong minh", "tu dong")),
            Map.entry("soa", List.of("soa", "kien truc huong dich vu", "service oriented", "microservices", "api gateway", "spring cloud", "rest", "openfeign")),
            Map.entry("agri", List.of("nong nghiep", "cay trong", "benh la", "sau benh", "la lua", "nhiet am dat")),
            Map.entry("web", List.of("web", "flutter", "spring boot", "portal", "giao dien", "he thong quan ly")),
            Map.entry("cv", List.of("xu ly anh", "thi giac may tinh", "computer vision", "phan loai", "nhan dien"))
    );

    private final String geminiApiKey;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;
    private volatile long embedCooldownUntilMs = 0L;

    @Autowired
    public VectorEmbeddingService(@Value("${app.ai.gemini-api-key:}") String geminiApiKey,
                                  @Autowired(required = false) ObjectMapper objectMapper) {
        this.geminiApiKey = geminiApiKey != null ? geminiApiKey.trim() : "";
        this.objectMapper = objectMapper != null ? objectMapper : new ObjectMapper();
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000);
        factory.setReadTimeout(15000);
        this.restClient = RestClient.builder().requestFactory(factory).build();
    }

    public int getEmbeddingDim() {
        return geminiApiKey.isEmpty() ? LOCAL_DIM : GEMINI_DIM;
    }

    public double[] embedText(String text) {
        String safe = text != null ? text.trim() : "";
        if (safe.isEmpty()) return new double[LOCAL_DIM];
        if (!geminiApiKey.isEmpty() && System.currentTimeMillis() >= embedCooldownUntilMs) {
            double[] remote = tryGeminiEmbedding(safe);
            if (remote != null && remote.length > 0) return remote;
        }
        return taoVectorNguNghia(safe);
    }

    private double[] tryGeminiEmbedding(String text) {
        try {
            Map<String, Object> body = Map.of(
                    "model", "models/gemini-embedding-001",
                    "content", Map.of("parts", List.of(Map.of("text", text))),
                    "outputDimensionality", GEMINI_DIM);
            String responseBody = restClient.post()
                    .uri(GEMINI_EMBED_URL)
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("x-goog-api-key", geminiApiKey)
                    .body(body)
                    .retrieve()
                    .body(String.class);
            JsonNode values = objectMapper.readTree(responseBody).path("embedding").path("values");
            if (!values.isArray() || values.isEmpty()) return null;
            double[] vec = new double[values.size()];
            for (int i = 0; i < values.size(); i++) vec[i] = values.get(i).asDouble();
            return l2Normalize(vec);
        } catch (Exception e) {
            if (e.getMessage() != null && e.getMessage().contains("429")) {
                embedCooldownUntilMs = System.currentTimeMillis() + 60_000L;
                log.warn("Gemini embedding chạm giới hạn 429 — tạm chuyển sang vector cục bộ trong 60s");
            } else {
                log.warn("Gemini embedding fallback to local semantic vector: {}", e.getMessage());
            }
            return null;
        }
    }

    public double[] taoVectorNguNghia(String text) {
        List<String> tokens = Arrays.stream(TextNormalizer.normalizeVietnamese(text).split("[^a-z0-9]+"))
                .filter(s -> !s.isEmpty()).toList();
        double[] vec = new double[LOCAL_DIM];

        for (String tok : tokens) {
            addHashedFeature(vec, "u:" + tok, 1.5);
            for (int i = 0; i <= tok.length() - 3; i++) {
                addHashedFeature(vec, "c:" + tok.substring(i, i + 3), 0.4);
            }
        }
        for (int i = 0; i < tokens.size() - 1; i++) {
            addHashedFeature(vec, "b:" + tokens.get(i) + "_" + tokens.get(i + 1), 2.0);
        }
        String padded = " " + String.join(" ", tokens) + " ";
        for (var entry : SYNONYM_GROUPS.entrySet()) {
            for (String phrase : entry.getValue()) {
                if (padded.contains(" " + phrase + " ")) {
                    addHashedFeature(vec, "concept:" + entry.getKey(), 3.2);
                }
            }
        }
        return l2Normalize(vec);
    }

    private void addHashedFeature(double[] vec, String feature, double weight) {
        int h = feature.hashCode();
        vec[Math.floorMod(h, vec.length)] += ((h >>> 31) == 0 ? 1.0 : -1.0) * weight;
    }

    private double[] l2Normalize(double[] vec) {
        double norm = 0.0;
        for (double v : vec) norm += v * v;
        norm = Math.sqrt(norm);
        if (norm == 0.0) return vec;
        double[] out = new double[vec.length];
        for (int i = 0; i < vec.length; i++) out[i] = vec[i] / norm;
        return out;
    }

    public double cosineSimilarity(double[] a, double[] b) {
        if (a == null || b == null || a.length == 0 || a.length != b.length) return 0.0;
        double dot = 0.0, normA = 0.0, normB = 0.0;
        for (int i = 0; i < a.length; i++) {
            dot += a[i] * b[i];
            normA += a[i] * a[i];
            normB += b[i] * b[i];
        }
        double denom = Math.sqrt(normA) * Math.sqrt(normB);
        return denom == 0.0 ? 0.0 : Math.max(0.0, Math.min(1.0, dot / denom));
    }

    public String toJson(double[] vector) {
        try {
            return objectMapper.writeValueAsString(vector);
        } catch (Exception e) {
            throw new RuntimeException("Không thể serialize vector embedding", e);
        }
    }

    public double[] fromJson(String json) {
        try {
            return objectMapper.readValue(json, double[].class);
        } catch (Exception e) {
            log.warn("Không thể parse vector embedding JSON: {}", e.getMessage());
            return new double[0];
        }
    }
}
