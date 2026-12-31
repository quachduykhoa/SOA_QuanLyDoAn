package com.soa.ai.helper;

import com.soa.ai.client.ChatClient;
import com.soa.ai.client.DeTaiClient;
import com.soa.ai.client.StorageClient;
import com.soa.ai.dto.AiDTOs.*;
import com.soa.ai.entity.TomTatChat;
import com.soa.ai.entity.VectorIndex;
import com.soa.ai.repository.VectorIndexRepository;
import com.soa.ai.service.ChatSummaryService;
import com.soa.ai.service.VectorEmbeddingService;
import com.soa.common.dto.ApiResponse;
import com.soa.common.util.TopicAuthUtils;
import feign.FeignException;
import dev.langchain4j.data.document.Document;
import dev.langchain4j.data.document.DocumentParser;
import dev.langchain4j.data.document.DocumentSplitter;
import dev.langchain4j.data.document.parser.apache.tika.ApacheTikaDocumentParser;
import dev.langchain4j.data.document.splitter.DocumentSplitters;
import dev.langchain4j.data.segment.TextSegment;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.util.*;

@Component
public class AiHelper {

    private static final Logger log = LoggerFactory.getLogger(AiHelper.class);
    private static final int MAX_PARSE_BYTES = 15 * 1024 * 1024;
    private static final int MAX_EXTRACTED_CHARS = 100_000;
    private static final int MAX_CHUNKS_PER_DOC = 30;

    private final DocumentParser documentParser = new ApacheTikaDocumentParser();
    private final DocumentSplitter documentSplitter = DocumentSplitters.recursive(500, 100);

    private final VectorIndexRepository vectorIndexRepository;
    private final VectorEmbeddingService embeddingService;
    private final DeTaiClient deTaiClient;
    private final StorageClient storageClient;

    public AiHelper(VectorIndexRepository vectorIndexRepository,
                    VectorEmbeddingService embeddingService,
                    DeTaiClient deTaiClient,
                    StorageClient storageClient) {
        this.vectorIndexRepository = vectorIndexRepository;
        this.embeddingService = embeddingService;
        this.deTaiClient = deTaiClient;
        this.storageClient = storageClient;
    }

    public VectorIndex upsertVector(String loai, String maDoiTuong, String maDeTai, String tieuDe, String sourceText, int expectedDim) {
        Optional<VectorIndex> existingOpt = vectorIndexRepository.findByLoaiDoiTuongAndMaDoiTuong(loai, maDoiTuong);
        if (existingOpt.isPresent()) {
            VectorIndex existing = existingOpt.get();
            double[] existingVec = embeddingService.fromJson(existing.getEmbeddingJson());
            if (sourceText.equals(existing.getVanBanNguon()) && (expectedDim <= 0 || existingVec.length == expectedDim)) {
                return existing;
            }
        }
        VectorIndex entity = existingOpt.orElseGet(() -> {
            VectorIndex created = new VectorIndex();
            created.setLoaiDoiTuong(loai);
            created.setMaDoiTuong(maDoiTuong);
            return created;
        });
        entity.setMaDeTai(maDeTai);
        entity.setTieuDe(tieuDe);
        entity.setVanBanNguon(sourceText);
        entity.setEmbeddingJson(embeddingService.toJson(embeddingService.embedText(sourceText)));
        return vectorIndexRepository.save(entity);
    }

    public Map<String, DeTaiClientDTO> fetchTopicMap() {
        Map<String, DeTaiClientDTO> topicMap = new LinkedHashMap<>();
        try {
            ApiResponse<List<DeTaiClientDTO>> res = deTaiClient.getAllDeTai();
            if (res != null && res.data() != null) {
                for (DeTaiClientDTO dt : res.data()) topicMap.put(dt.maDeTai(), dt);
            }
        } catch (Exception e) {
            log.warn("Lỗi lấy danh sách đề tài từ detai-service: {}", e.getMessage());
        }
        return topicMap;
    }

    public List<TextSegment> tachNoiDungTaiLieu(byte[] fileBytes, String fileName) {
        if (fileBytes == null || fileBytes.length == 0 || fileBytes.length > MAX_PARSE_BYTES) {
            if (fileBytes != null && fileBytes.length > MAX_PARSE_BYTES) {
                log.warn("Bỏ qua file '{}' vì vượt giới hạn 15MB chống Zip-Bomb ({} bytes)", fileName, fileBytes.length);
            }
            return List.of();
        }
        try (ByteArrayInputStream in = new ByteArrayInputStream(fileBytes)) {
            Document doc = documentParser.parse(in);
            if (doc == null || doc.text() == null || doc.text().isBlank()) return List.of();
            if (doc.text().length() > MAX_EXTRACTED_CHARS) {
                doc = Document.from(doc.text().substring(0, MAX_EXTRACTED_CHARS));
            }
            List<TextSegment> segments = documentSplitter.split(doc);
            return segments.size() > MAX_CHUNKS_PER_DOC ? segments.subList(0, MAX_CHUNKS_PER_DOC) : segments;
        } catch (Exception e) {
            log.warn("Không thể trích xuất nội dung file '{}' để tách chunk: {}", fileName, e.getMessage());
            return List.of();
        }
    }

    public int indexDocumentChunks(TaiLieuClientDTO tl, String authRole, String authMaDinhDanh, int expectedDim) {
        if (tl == null || tl.id() == null) return 0;
        try {
            byte[] fileBytes = storageClient.downloadFileBytes(tl.id(), authRole, authMaDinhDanh);
            List<TextSegment> chunks = tachNoiDungTaiLieu(fileBytes, tl.tenFile());
            int indexed = 0;
            for (int i = 0; i < chunks.size(); i++) {
                String chunkText = chunks.get(i).text();
                if (chunkText != null && !chunkText.isBlank()) {
                    upsertVector("TAILIEU_CHUNK", tl.id() + "#chunk_" + (i + 1), tl.maDeTai(), tl.tenFile(), chunkText, expectedDim);
                    indexed++;
                }
            }
            return indexed;
        } catch (Exception e) {
            log.warn("Không thể tải nội dung file {} từ storage-service: {}", tl.id(), e.getMessage());
            return 0;
        }
    }

    public String buildTopicText(DeTaiClientDTO dt) {
        return String.join(" | ", safe(dt.maDeTai()), safe(dt.tenDeTai()), safe(dt.moTa()),
                safe(dt.linhVuc()), safe(dt.tenGvhd()));
    }

    public String buildDocumentText(TaiLieuClientDTO tl, DeTaiClientDTO topic) {
        return String.join(" | ", safe(tl.tenFile()).replace('_', ' '), safe(tl.loaiTaiLieu()).replace('_', ' '),
                safe(tl.maDeTai()), topic != null ? safe(topic.tenDeTai()) : "",
                topic != null ? safe(topic.linhVuc()) : "");
    }

    public Map<String, VectorIndex> loadVectorMap(String loaiDoiTuong) {
        Map<String, VectorIndex> map = new HashMap<>();
        for (VectorIndex idx : vectorIndexRepository.findByLoaiDoiTuong(loaiDoiTuong)) {
            if (idx.getMaDoiTuong() != null) map.put(idx.getMaDoiTuong(), idx);
        }
        return map;
    }

    public Map<String, List<VectorIndex>> loadChunksByDocId() {
        Map<String, List<VectorIndex>> map = new HashMap<>();
        for (VectorIndex chunk : vectorIndexRepository.findByLoaiDoiTuong("TAILIEU_CHUNK")) {
            String key = chunk.getMaDoiTuong();
            if (key == null) continue;
            int hashIdx = key.indexOf("#chunk_");
            String docId = hashIdx >= 0 ? key.substring(0, hashIdx) : key;
            map.computeIfAbsent(docId, k -> new ArrayList<>()).add(chunk);
        }
        return map;
    }

    public double scoreAgainst(VectorIndex cached, String fallbackText,
                               double[] queryVec, double[] localQueryVec) {
        if (cached != null) {
            double[] vec = embeddingService.fromJson(cached.getEmbeddingJson());
            if (vec.length == queryVec.length) return embeddingService.cosineSimilarity(queryVec, vec);
            if (vec.length == localQueryVec.length) return embeddingService.cosineSimilarity(localQueryVec, vec);
        }
        return embeddingService.cosineSimilarity(localQueryVec, embeddingService.taoVectorNguNghia(fallbackText));
    }

    public String safe(String s) {
        return s != null ? s : "";
    }

    public int danhChiMucTaiLieu(Map<String, DeTaiClientDTO> topicMap, String authRole, String authMaDinhDanh, int expectedDim) {
        int count = 0;
        try {
            ApiResponse<List<TaiLieuClientDTO>> tlRes = storageClient.getVisibleDocuments(authRole, authMaDinhDanh);
            if (tlRes != null && tlRes.data() != null) {
                for (TaiLieuClientDTO tl : tlRes.data()) {
                    if ("CHI_MINH_TOI".equalsIgnoreCase(tl.cheDoXem())) continue;
                    DeTaiClientDTO topic = topicMap.get(tl.maDeTai());
                    upsertVector("TAILIEU", String.valueOf(tl.id()), tl.maDeTai(), tl.tenFile(), buildDocumentText(tl, topic), expectedDim);
                    count += 1 + indexDocumentChunks(tl, authRole, authMaDinhDanh, expectedDim);
                }
            }
        } catch (Exception e) {
            log.warn("Không thể đồng bộ tài liệu khi reindex: {}", e.getMessage());
        }
        return count;
    }

    public List<SemanticSearchItem> scoreTopics(double[] queryVec, double[] localQueryVec,
                                                Map<String, DeTaiClientDTO> topicMap) {
        Map<String, VectorIndex> topicVectors = loadVectorMap("DETAI");
        List<SemanticSearchItem> results = new ArrayList<>();
        for (DeTaiClientDTO dt : topicMap.values()) {
            double score = scoreAgainst(topicVectors.get(dt.maDeTai()), buildTopicText(dt), queryVec, localQueryVec);
            if (score > 0.05) {
                results.add(new SemanticSearchItem("DETAI", dt.maDeTai(), dt.maDeTai(), dt.tenDeTai(),
                        "GVHD: " + safe(dt.tenGvhd()) + " • Lĩnh vực: " + safe(dt.linhVuc()),
                        Math.round(score * 1000.0) / 1000.0, dt));
            }
        }
        return results;
    }

    public List<SemanticSearchItem> scoreDocuments(double[] queryVec, double[] localQueryVec,
                                                   Map<String, DeTaiClientDTO> topicMap,
                                                   String authRole, String authMaDinhDanh) {
        Map<String, VectorIndex> docVectors = loadVectorMap("TAILIEU");
        Map<String, List<VectorIndex>> chunksByDocId = loadChunksByDocId();
        List<SemanticSearchItem> results = new ArrayList<>();
        try {
            ApiResponse<List<TaiLieuClientDTO>> tlRes = storageClient.getVisibleDocuments(authRole, authMaDinhDanh);
            if (tlRes == null || tlRes.data() == null) return results;
            for (TaiLieuClientDTO tl : tlRes.data()) {
                if ("CHI_MINH_TOI".equalsIgnoreCase(tl.cheDoXem())) continue;
                String docId = String.valueOf(tl.id());
                DeTaiClientDTO topic = topicMap.get(tl.maDeTai());
                double bestScore = scoreAgainst(docVectors.get(docId), buildDocumentText(tl, topic), queryVec, localQueryVec);
                String matchedSnippet = null;

                for (VectorIndex chunkIdx : chunksByDocId.getOrDefault(docId, List.of())) {
                    double[] chunkVec = embeddingService.fromJson(chunkIdx.getEmbeddingJson());
                    double[] qv = chunkVec.length == queryVec.length ? queryVec
                            : (chunkVec.length == localQueryVec.length ? localQueryVec : null);
                    if (qv == null) continue;
                    double chunkScore = embeddingService.cosineSimilarity(qv, chunkVec);
                    if (chunkScore > bestScore) {
                        bestScore = chunkScore;
                        String clean = safe(chunkIdx.getVanBanNguon()).replaceAll("\\s+", " ").trim();
                        matchedSnippet = clean.length() <= 140 ? clean : clean.substring(0, 140) + "...";
                    }
                }
                if (bestScore > 0.05) {
                    String baseMeta = "Đề tài: " + tl.maDeTai() + " • Loại: " + safe(tl.loaiTaiLieu()) + " • Chế độ: " + safe(tl.cheDoXem());
                    String desc = matchedSnippet != null ? baseMeta + " • Đoạn khớp: \"" + matchedSnippet + "\"" : baseMeta;
                    results.add(new SemanticSearchItem("TAILIEU", docId, tl.maDeTai(), tl.tenFile(),
                            desc, Math.round(bestScore * 1000.0) / 1000.0, tl));
                }
            }
        } catch (Exception e) {
            log.warn("Lỗi lấy danh sách tài liệu từ storage-service: {}", e.getMessage());
        }
        return results;
    }

    public void requireAdmin(String authRole) {
        if (!"ADMIN".equals(authRole)) {
            throw new SecurityException("Chỉ Quản trị viên (ADMIN) mới có quyền kích hoạt đồng bộ lại chỉ mục vector AI");
        }
    }

    public void requireLoggedIn(String authMaDinhDanh, String actionName) {
        if (TopicAuthUtils.isBlank(authMaDinhDanh)) {
            throw new SecurityException("Bạn cần đăng nhập để sử dụng " + actionName);
        }
    }

    public void validateSearchRequest(SemanticSearchRequest req, String authMaDinhDanh) {
        requireLoggedIn(authMaDinhDanh, "tính năng Tìm kiếm ngữ nghĩa AI");
        if (req == null || TopicAuthUtils.isBlank(req.query())) {
            throw new IllegalArgumentException("Từ khóa tìm kiếm ngữ nghĩa không được để trống");
        }
    }

    public String normalizeSearchType(String loai) {
        return TopicAuthUtils.upperOrDefault(loai, "ALL");
    }

    public int normalizeTopK(Integer topK) {
        return (topK != null && topK > 0) ? Math.min(topK, 50) : 10;
    }

    public List<TinNhanClientDTO> fetchUnreadMessages(ChatClient chatClient, String maDeTai,
                                                      String authRole, String authMaDinhDanh) {
        try {
            ApiResponse<List<TinNhanClientDTO>> res = chatClient.getUnreadMessages(maDeTai, authRole, authMaDinhDanh);
            return (res != null && res.data() != null) ? res.data() : List.of();
        } catch (FeignException.Forbidden e) {
            throw new SecurityException("Bạn không có quyền xem phòng chat của đề tài " + maDeTai);
        } catch (FeignException.NotFound e) {
            throw new IllegalArgumentException("Không tìm thấy đề tài: " + maDeTai);
        } catch (Exception e) {
            throw new IllegalStateException("Không thể kết nối chat-service để lấy tin chưa đọc: " + e.getMessage());
        }
    }

    public TomTatChatResponse emptySummaryResponse(String maDeTai) {
        return new TomTatChatResponse(maDeTai, 0, 0L,
                "Hiện tại bạn không có tin nhắn chưa đọc nào trong phòng chat đề tài " + maDeTai + ".",
                "NONE", java.time.LocalDateTime.now());
    }

    public TomTatChatResponse toCachedSummaryResponse(TomTatChat cached) {
        return new TomTatChatResponse(cached.getMaDeTai(), cached.getSoTinNhan(),
                cached.getDenMsgId(), cached.getNoiDungTomTat(), "CACHE", cached.getNgayTao());
    }

    public TomTatChat buildSummaryEntity(String maDeTai, String maNguoiDung, Long maxMsgId,
                                         int count, ChatSummaryService.SummaryResult result) {
        TomTatChat saved = new TomTatChat();
        saved.setMaDeTai(maDeTai);
        saved.setMaNguoiDung(maNguoiDung);
        saved.setDenMsgId(maxMsgId);
        saved.setSoTinNhan(count);
        saved.setNoiDungTomTat(result.text());
        return saved;
    }

    public List<SemanticSearchItem> rankSearchResults(SemanticSearchRequest req, double[] queryVec,
                                                      Map<String, DeTaiClientDTO> topicMap,
                                                      String role, String maUser) {
        String loai = normalizeSearchType(req.loai());
        int topK = normalizeTopK(req.topK());
        double[] localQueryVec = embeddingService.taoVectorNguNghia(req.query());
        List<SemanticSearchItem> results = new ArrayList<>();
        if ("ALL".equals(loai) || "DETAI".equals(loai)) {
            results.addAll(scoreTopics(queryVec, localQueryVec, topicMap));
        }
        if ("ALL".equals(loai) || "TAILIEU".equals(loai)) {
            results.addAll(scoreDocuments(queryVec, localQueryVec, topicMap, role, maUser));
        }
        results.sort(Comparator.comparingDouble(SemanticSearchItem::similarityScore).reversed());
        return results.size() > topK ? results.subList(0, topK) : results;
    }
}
