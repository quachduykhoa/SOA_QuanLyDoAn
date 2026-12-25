package com.soa.ai.service;

import com.soa.ai.client.ChatClient;
import com.soa.ai.client.DeTaiClient;
import com.soa.ai.client.StorageClient;
import com.soa.ai.dto.AiDTOs.*;
import com.soa.ai.entity.TomTatChat;
import com.soa.ai.entity.VectorIndex;
import com.soa.ai.repository.TomTatChatRepository;
import com.soa.ai.repository.VectorIndexRepository;
import com.soa.common.dto.ApiResponse;
import dev.langchain4j.data.document.Document;
import dev.langchain4j.data.document.DocumentParser;
import dev.langchain4j.data.document.DocumentSplitter;
import dev.langchain4j.data.document.parser.apache.tika.ApacheTikaDocumentParser;
import dev.langchain4j.data.document.splitter.DocumentSplitters;
import dev.langchain4j.data.segment.TextSegment;
import feign.FeignException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class AiService {

    private static final Logger log = LoggerFactory.getLogger(AiService.class);
    private static final int MAX_PARSE_BYTES = 15 * 1024 * 1024;
    private static final int MAX_EXTRACTED_CHARS = 100_000;
    private static final int MAX_CHUNKS_PER_DOC = 30;

    private final DocumentParser documentParser = new ApacheTikaDocumentParser();
    private final DocumentSplitter documentSplitter = DocumentSplitters.recursive(500, 100);

    private final VectorIndexRepository vectorIndexRepository;
    private final TomTatChatRepository tomTatChatRepository;
    private final VectorEmbeddingService embeddingService;
    private final ChatSummaryService chatSummaryService;
    private final DeTaiClient deTaiClient;
    private final StorageClient storageClient;
    private final ChatClient chatClient;

    public AiService(VectorIndexRepository vectorIndexRepository,
                     TomTatChatRepository tomTatChatRepository,
                     VectorEmbeddingService embeddingService,
                     ChatSummaryService chatSummaryService,
                     DeTaiClient deTaiClient,
                     StorageClient storageClient,
                     ChatClient chatClient) {
        this.vectorIndexRepository = vectorIndexRepository;
        this.tomTatChatRepository = tomTatChatRepository;
        this.embeddingService = embeddingService;
        this.chatSummaryService = chatSummaryService;
        this.deTaiClient = deTaiClient;
        this.storageClient = storageClient;
        this.chatClient = chatClient;
    }

    private VectorIndex upsertVector(String loai, String maDoiTuong, String maDeTai, String tieuDe, String sourceText, int expectedDim) {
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

    private Map<String, DeTaiClientDTO> fetchTopicMap() {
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

    List<TextSegment> parseAndSplitDocument(byte[] fileBytes, String fileName) {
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

    private int indexDocumentChunks(TaiLieuClientDTO tl, String authRole, String authMaDinhDanh, int expectedDim) {
        if (tl == null || tl.id() == null) return 0;
        try {
            byte[] fileBytes = storageClient.downloadFileBytes(tl.id(), authRole, authMaDinhDanh);
            List<TextSegment> chunks = parseAndSplitDocument(fileBytes, tl.tenFile());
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

    private String buildTopicText(DeTaiClientDTO dt) {
        return String.join(" | ", safe(dt.maDeTai()), safe(dt.tenDeTai()), safe(dt.moTa()),
                safe(dt.linhVuc()), safe(dt.tenGvhd()));
    }

    private String buildDocText(TaiLieuClientDTO tl, DeTaiClientDTO topic) {
        return String.join(" | ", safe(tl.tenFile()).replace('_', ' '), safe(tl.loaiTaiLieu()).replace('_', ' '),
                safe(tl.maDeTai()), topic != null ? safe(topic.tenDeTai()) : "",
                topic != null ? safe(topic.linhVuc()) : "");
    }

    private Map<String, VectorIndex> loadVectorMap(String loaiDoiTuong) {
        Map<String, VectorIndex> map = new HashMap<>();
        for (VectorIndex idx : vectorIndexRepository.findByLoaiDoiTuong(loaiDoiTuong)) {
            if (idx.getMaDoiTuong() != null) {
                map.put(idx.getMaDoiTuong(), idx);
            }
        }
        return map;
    }

    private Map<String, List<VectorIndex>> loadChunksByDocId() {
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

    private double[] resolveVector(VectorIndex cached, String fallbackText, int expectedDim) {
        if (cached != null) {
            double[] vec = embeddingService.fromJson(cached.getEmbeddingJson());
            if (vec.length == expectedDim) {
                return vec;
            }
        }
        return embeddingService.computeLocalSemanticVector(fallbackText);
    }

    public int reindexAll(String authRole, String authMaDinhDanh) {
        if (!"ADMIN".equals(authRole)) {
            throw new SecurityException("Chỉ Quản trị viên (ADMIN) mới có quyền kích hoạt đồng bộ lại chỉ mục vector AI");
        }
        int expectedDim = embeddingService.getEmbeddingDim();
        Map<String, DeTaiClientDTO> topicMap = fetchTopicMap();
        int count = 0;

        for (DeTaiClientDTO dt : topicMap.values()) {
            upsertVector("DETAI", dt.maDeTai(), dt.maDeTai(), dt.tenDeTai(), buildTopicText(dt), expectedDim);
            count++;
        }

        try {
            ApiResponse<List<TaiLieuClientDTO>> tlRes = storageClient.getVisibleDocuments(authRole, authMaDinhDanh);
            if (tlRes != null && tlRes.data() != null) {
                for (TaiLieuClientDTO tl : tlRes.data()) {
                    if ("CHI_MINH_TOI".equalsIgnoreCase(tl.cheDoXem())) continue;
                    DeTaiClientDTO topic = topicMap.get(tl.maDeTai());
                    upsertVector("TAILIEU", String.valueOf(tl.id()), tl.maDeTai(), tl.tenFile(), buildDocText(tl, topic), expectedDim);
                    count += 1 + indexDocumentChunks(tl, authRole, authMaDinhDanh, expectedDim);
                }
            }
        } catch (Exception e) {
            log.warn("Không thể đồng bộ tài liệu khi reindex: {}", e.getMessage());
        }
        return count;
    }

    public List<SemanticSearchItem> semanticSearch(SemanticSearchRequest req, String authRole, String authMaDinhDanh) {
        if (authMaDinhDanh == null || authMaDinhDanh.isBlank()) {
            throw new SecurityException("Bạn cần đăng nhập để sử dụng tính năng Tìm kiếm ngữ nghĩa AI");
        }
        if (req == null || req.query() == null || req.query().isBlank()) {
            throw new IllegalArgumentException("Từ khóa tìm kiếm ngữ nghĩa không được để trống");
        }
        String targetLoai = req.loai() != null ? req.loai().trim().toUpperCase(Locale.ROOT) : "ALL";
        int topK = (req.topK() != null && req.topK() > 0) ? Math.min(req.topK(), 50) : 10;

        double[] queryVec = embeddingService.embedText(req.query());
        int expectedDim = queryVec.length;
        Map<String, DeTaiClientDTO> topicMap = fetchTopicMap();
        List<SemanticSearchItem> results = new ArrayList<>();

        if ("ALL".equals(targetLoai) || "DETAI".equals(targetLoai)) {
            Map<String, VectorIndex> topicVectors = loadVectorMap("DETAI");
            for (DeTaiClientDTO dt : topicMap.values()) {
                double[] vec = resolveVector(topicVectors.get(dt.maDeTai()), buildTopicText(dt), expectedDim);
                double score = embeddingService.cosineSimilarity(queryVec, vec);
                if (score > 0.05) {
                    results.add(new SemanticSearchItem("DETAI", dt.maDeTai(), dt.maDeTai(), dt.tenDeTai(),
                            "GVHD: " + safe(dt.tenGvhd()) + " • Lĩnh vực: " + safe(dt.linhVuc()),
                            Math.round(score * 1000.0) / 1000.0, dt));
                }
            }
        }

        if ("ALL".equals(targetLoai) || "TAILIEU".equals(targetLoai)) {
            Map<String, VectorIndex> docVectors = loadVectorMap("TAILIEU");
            Map<String, List<VectorIndex>> chunksByDocId = loadChunksByDocId();
            try {
                ApiResponse<List<TaiLieuClientDTO>> tlRes = storageClient.getVisibleDocuments(authRole, authMaDinhDanh);
                if (tlRes != null && tlRes.data() != null) {
                    for (TaiLieuClientDTO tl : tlRes.data()) {
                        if ("CHI_MINH_TOI".equalsIgnoreCase(tl.cheDoXem())) continue;
                        String docId = String.valueOf(tl.id());
                        DeTaiClientDTO topic = topicMap.get(tl.maDeTai());
                        double[] docVec = resolveVector(docVectors.get(docId), buildDocText(tl, topic), expectedDim);
                        double bestScore = embeddingService.cosineSimilarity(queryVec, docVec);
                        String matchedSnippet = null;

                        for (VectorIndex chunkIdx : chunksByDocId.getOrDefault(docId, List.of())) {
                            double[] chunkVec = embeddingService.fromJson(chunkIdx.getEmbeddingJson());
                            if (chunkVec.length != expectedDim) continue;
                            double chunkScore = embeddingService.cosineSimilarity(queryVec, chunkVec);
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
                }
            } catch (Exception e) {
                log.warn("Lỗi lấy danh sách tài liệu từ storage-service: {}", e.getMessage());
            }
        }

        results.sort(Comparator.comparingDouble(SemanticSearchItem::similarityScore).reversed());
        return results.size() > topK ? results.subList(0, topK) : results;
    }

    public TomTatChatResponse summarizeUnreadChat(String maDeTai, String authRole, String authMaDinhDanh) {
        if (authMaDinhDanh == null || authMaDinhDanh.isBlank()) {
            throw new SecurityException("Bạn cần đăng nhập để sử dụng AI tóm tắt tin nhắn");
        }
        List<TinNhanClientDTO> unread;
        try {
            ApiResponse<List<TinNhanClientDTO>> res = chatClient.getUnreadMessages(maDeTai, authRole, authMaDinhDanh);
            unread = (res != null && res.data() != null) ? res.data() : List.of();
        } catch (FeignException.Forbidden e) {
            throw new SecurityException("Bạn không có quyền xem phòng chat của đề tài " + maDeTai);
        } catch (FeignException.NotFound e) {
            throw new IllegalArgumentException("Không tìm thấy đề tài: " + maDeTai);
        } catch (Exception e) {
            throw new IllegalStateException("Không thể kết nối chat-service để lấy tin chưa đọc: " + e.getMessage());
        }
        if (unread.isEmpty()) {
            return new TomTatChatResponse(maDeTai, 0, 0L,
                    "Hiện tại bạn không có tin nhắn chưa đọc nào trong phòng chat đề tài " + maDeTai + ".",
                    "NONE", LocalDateTime.now());
        }

        Long maxMsgId = unread.get(unread.size() - 1).id();
        Optional<TomTatChat> cachedOpt = tomTatChatRepository
                .findTopByMaDeTaiAndMaNguoiDungAndDenMsgIdOrderByNgayTaoDesc(maDeTai, authMaDinhDanh, maxMsgId);
        if (cachedOpt.isPresent()) {
            TomTatChat cached = cachedOpt.get();
            return new TomTatChatResponse(maDeTai, cached.getSoTinNhan(), cached.getDenMsgId(),
                    cached.getNoiDungTomTat(), "CACHE", cached.getNgayTao());
        }

        ChatSummaryService.SummaryResult result = chatSummaryService.summarize(maDeTai, unread);
        TomTatChat saved = new TomTatChat();
        saved.setMaDeTai(maDeTai);
        saved.setMaNguoiDung(authMaDinhDanh);
        saved.setDenMsgId(maxMsgId);
        saved.setSoTinNhan(unread.size());
        saved.setNoiDungTomTat(result.text());
        saved = tomTatChatRepository.save(saved);
        return new TomTatChatResponse(maDeTai, unread.size(), maxMsgId, result.text(), result.source(), saved.getNgayTao());
    }

    private String safe(String s) {
        return s != null ? s : "";
    }
}
