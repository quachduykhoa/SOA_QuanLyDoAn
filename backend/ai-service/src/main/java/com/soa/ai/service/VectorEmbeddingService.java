package com.soa.ai.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.soa.common.util.TextNormalizer;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.model.embedding.EmbeddingModel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
public class VectorEmbeddingService {

    private static final Logger log = LoggerFactory.getLogger(VectorEmbeddingService.class);
    private static final int LOCAL_DIM = 256;

    private static final Map<String, List<String>> SYNONYM_GROUPS = Map.ofEntries(
            Map.entry("ai", List.of("ai", "tri tue nhan tao", "artificial intelligence", "hoc may", "machine learning", "hoc sau", "deep learning", "cnn", "neural", "no ron")),
            Map.entry("iot", List.of("iot", "internet of things", "cam bien", "sensor", "esp32", "arduino", "thong minh", "tu dong")),
            Map.entry("soa", List.of("soa", "kien truc huong dich vu", "service oriented", "microservices", "api gateway", "spring cloud", "rest", "openfeign")),
            Map.entry("agri", List.of("nong nghiep", "cay trong", "benh la", "sau benh", "la lua", "nhiet am dat")),
            Map.entry("web", List.of("web", "flutter", "spring boot", "portal", "giao dien", "he thong quan ly")),
            Map.entry("cv", List.of("xu ly anh", "thi giac may tinh", "computer vision", "phan loai", "nhan dien"))
    );

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final Optional<EmbeddingModel> geminiEmbeddingModel;

    public VectorEmbeddingService() {
        this.geminiEmbeddingModel = Optional.empty();
    }

    @Autowired
    public VectorEmbeddingService(Optional<EmbeddingModel> geminiEmbeddingModel) {
        this.geminiEmbeddingModel = geminiEmbeddingModel != null ? geminiEmbeddingModel : Optional.empty();
    }

    public double[] embedText(String text) {
        String safe = text != null ? text.trim() : "";
        if (safe.isEmpty()) {
            return new double[LOCAL_DIM];
        }
        if (geminiEmbeddingModel.isPresent()) {
            double[] remote = tryGeminiEmbedding(geminiEmbeddingModel.get(), safe);
            if (remote != null && remote.length > 0) {
                return remote;
            }
        }
        return computeLocalSemanticVector(safe);
    }

    private double[] tryGeminiEmbedding(EmbeddingModel model, String text) {
        try {
            Embedding emb = model.embed(text).content();
            if (emb != null && emb.vector() != null && emb.vector().length > 0) {
                float[] raw = emb.vector();
                double[] vec = new double[raw.length];
                for (int i = 0; i < raw.length; i++) {
                    vec[i] = raw[i];
                }
                return l2Normalize(vec);
            }
        } catch (Exception e) {
            log.warn("LangChain4j Gemini embedding fallback to local semantic vector: {}", e.getMessage());
        }
        return null;
    }

    public double[] computeLocalSemanticVector(String text) {
        String normalized = TextNormalizer.normalizeVietnamese(text);
        double[] vec = new double[LOCAL_DIM];

        List<String> validTokens = new ArrayList<>();
        for (String tok : normalized.split("[^a-z0-9]+")) {
            if (!tok.isEmpty()) validTokens.add(tok);
        }

        themTuDon(vec, validTokens);
        themCumHaiTu(vec, validTokens);
        themNhomTuDongNghia(vec, validTokens);
        return l2Normalize(vec);
    }

    private void themTuDon(double[] vec, List<String> validTokens) {
        for (String tok : validTokens) {
            addHashedFeature(vec, "u:" + tok, 1.5);
            for (int i = 0; i <= tok.length() - 3; i++) {
                addHashedFeature(vec, "c:" + tok.substring(i, i + 3), 0.4);
            }
        }
    }

    private void themCumHaiTu(double[] vec, List<String> validTokens) {
        for (int i = 0; i < validTokens.size() - 1; i++) {
            addHashedFeature(vec, "b:" + validTokens.get(i) + "_" + validTokens.get(i + 1), 2.0);
        }
    }

    private void themNhomTuDongNghia(double[] vec, List<String> validTokens) {
        String padded = " " + String.join(" ", validTokens) + " ";
        for (Map.Entry<String, List<String>> entry : SYNONYM_GROUPS.entrySet()) {
            for (String phrase : entry.getValue()) {
                if (padded.contains(" " + phrase + " ")) {
                    addHashedFeature(vec, "concept:" + entry.getKey(), 3.2);
                }
            }
        }
    }

    private void addHashedFeature(double[] vec, String feature, double weight) {
        int h = feature.hashCode();
        int idx = Math.floorMod(h, vec.length);
        double sign = ((h >>> 31) == 0) ? 1.0 : -1.0;
        vec[idx] += sign * weight;
    }

    private double[] l2Normalize(double[] vec) {
        double norm = 0.0;
        for (double v : vec) {
            norm += v * v;
        }
        norm = Math.sqrt(norm);
        if (norm == 0.0) return vec;
        double[] out = new double[vec.length];
        for (int i = 0; i < vec.length; i++) {
            out[i] = vec[i] / norm;
        }
        return out;
    }

    public double cosineSimilarity(double[] a, double[] b) {
        if (a == null || b == null || a.length == 0 || a.length != b.length) {
            return 0.0;
        }
        double dot = 0.0, normA = 0.0, normB = 0.0;
        for (int i = 0; i < a.length; i++) {
            dot += a[i] * b[i];
            normA += a[i] * a[i];
            normB += b[i] * b[i];
        }
        double denom = Math.sqrt(normA) * Math.sqrt(normB);
        if (denom == 0.0) return 0.0;
        return Math.max(0.0, Math.min(1.0, dot / denom));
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
            return new double[0];
        }
    }
}
