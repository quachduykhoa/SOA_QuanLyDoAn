package com.soa.ai.service;

import com.soa.ai.client.ChatClient;
import com.soa.ai.client.DeTaiClient;
import com.soa.ai.client.StorageClient;
import com.soa.ai.dto.AiDTOs.*;
import com.soa.ai.dto.ApiResponse;
import com.soa.ai.entity.TomTatChat;
import com.soa.ai.entity.VectorIndex;
import com.soa.ai.repository.TomTatChatRepository;
import com.soa.ai.repository.VectorIndexRepository;
import com.soa.ai.service.interfaces.IAiService;
import dev.langchain4j.data.segment.TextSegment;
import feign.FeignException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Service
public class AiService implements IAiService {

    private static final Logger log = LoggerFactory.getLogger(AiService.class);

    private final VectorIndexRepository vectorIndexRepository;
    private final TomTatChatRepository tomTatChatRepository;
    private final VectorEmbeddingService embeddingService;
    private final DocumentChunkingService chunkingService;
    private final ChatSummaryService chatSummaryService;
    private final DeTaiClient deTaiClient;
    private final StorageClient storageClient;
    private final ChatClient chatClient;

    public AiService(VectorIndexRepository vectorIndexRepository,
                     TomTatChatRepository tomTatChatRepository,
                     VectorEmbeddingService embeddingService,
                     DocumentChunkingService chunkingService,
                     ChatSummaryService chatSummaryService,
                     DeTaiClient deTaiClient,
                     StorageClient storageClient,
                     ChatClient chatClient) {
        this.vectorIndexRepository = vectorIndexRepository;
        this.tomTatChatRepository = tomTatChatRepository;
        this.embeddingService = embeddingService;
        this.chunkingService = chunkingService;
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
            boolean sameDim = expectedDim <= 0 || existingVec.length == expectedDim;
            if (sourceText.equals(existing.getVanBanNguon()) && sameDim) {
                return existing;
            }
            existing.setMaDeTai(maDeTai);
            existing.setTieuDe(tieuDe);
            existing.setVanBanNguon(sourceText);
            existing.setEmbeddingJson(embeddingService.toJson(embeddingService.embedText(sourceText)));
            return vectorIndexRepository.save(existing);
        }
        VectorIndex created = new VectorIndex();
        created.setLoaiDoiTuong(loai);
        created.setMaDoiTuong(maDoiTuong);
        created.setMaDeTai(maDeTai);
        created.setTieuDe(tieuDe);
        created.setVanBanNguon(sourceText);
        created.setEmbeddingJson(embeddingService.toJson(embeddingService.embedText(sourceText)));
        return vectorIndexRepository.save(created);
    }

    private String buildTopicSourceText(DeTaiClientDTO dt) {
        return String.join(" | ",
                safe(dt.getMaDeTai()),
                safe(dt.getTenDeTai()),
                safe(dt.getMoTa()),
                safe(dt.getLinhVuc()),
                safe(dt.getTenGvhd()));
    }

    private String buildDocumentSourceText(TaiLieuClientDTO tl, DeTaiClientDTO topic) {
        String topicTitle = topic != null ? safe(topic.getTenDeTai()) : "";
        String topicField = topic != null ? safe(topic.getLinhVuc()) : "";
        return String.join(" | ",
                safe(tl.getTenFile()).replace('_', ' '),
                safe(tl.getLoaiTaiLieu()).replace('_', ' '),
                safe(tl.getMaDeTai()),
                topicTitle,
                topicField);
    }

    private record KetQuaDoanVan(double diemCaoNhat, String doanKhop) {}

    private Map<String, DeTaiClientDTO> layMapDeTai() {
        Map<String, DeTaiClientDTO> topicMap = new LinkedHashMap<>();
        try {
            ApiResponse<List<DeTaiClientDTO>> dtRes = deTaiClient.getAllDeTai();
            if (dtRes != null && dtRes.getData() != null) {
                for (DeTaiClientDTO dt : dtRes.getData()) {
                    topicMap.put(dt.getMaDeTai(), dt);
                }
            }
        } catch (Exception e) {
            log.warn("Lỗi lấy danh sách đề tài từ detai-service: {}", e.getMessage());
        }
        return topicMap;
    }

    private int reindexDeTai(Map<String, DeTaiClientDTO> topicMap, int expectedDim) {
        int count = 0;
        for (DeTaiClientDTO dt : topicMap.values()) {
            upsertVector("DETAI", dt.getMaDeTai(), dt.getMaDeTai(), dt.getTenDeTai(), buildTopicSourceText(dt), expectedDim);
            count++;
        }
        return count;
    }

    private int reindexTaiLieu(Map<String, DeTaiClientDTO> topicMap, String authRole, String authMaDinhDanh, int expectedDim) {
        int count = 0;
        try {
            ApiResponse<List<TaiLieuClientDTO>> tlRes = storageClient.getVisibleDocuments(authRole, authMaDinhDanh);
            if (tlRes == null || tlRes.getData() == null) return 0;
            for (TaiLieuClientDTO tl : tlRes.getData()) {
                if ("CHI_MINH_TOI".equalsIgnoreCase(tl.getCheDoXem())) continue;
                DeTaiClientDTO topic = topicMap.get(tl.getMaDeTai());
                upsertVector("TAILIEU", String.valueOf(tl.getId()), tl.getMaDeTai(), tl.getTenFile(),
                        buildDocumentSourceText(tl, topic), expectedDim);
                count++;
                count += indexDocumentChunks(tl, authRole, authMaDinhDanh, expectedDim);
            }
        } catch (Exception e) {
            log.warn("Không thể đồng bộ tài liệu khi reindex: {}", e.getMessage());
        }
        return count;
    }

    @Override
    @Transactional
    public int reindexAll(String authRole, String authMaDinhDanh) {
        if (!"ADMIN".equals(authRole)) {
            throw new SecurityException("Chỉ Quản trị viên (ADMIN) mới có quyền kích hoạt đồng bộ lại chỉ mục vector AI");
        }
        int expectedDim = embeddingService.embedText("qnu").length;
        Map<String, DeTaiClientDTO> topicMap = layMapDeTai();
        int count = reindexDeTai(topicMap, expectedDim);
        count += reindexTaiLieu(topicMap, authRole, authMaDinhDanh, expectedDim);
        return count;
    }

    private List<SemanticSearchItem> timDeTai(Collection<DeTaiClientDTO> topics, double[] queryVec, int expectedDim) {
        List<SemanticSearchItem> items = new ArrayList<>();
        for (DeTaiClientDTO dt : topics) {
            VectorIndex idx = upsertVector("DETAI", dt.getMaDeTai(), dt.getMaDeTai(), dt.getTenDeTai(),
                    buildTopicSourceText(dt), expectedDim);
            double score = embeddingService.cosineSimilarity(queryVec, embeddingService.fromJson(idx.getEmbeddingJson()));
            if (score > 0.05) {
                SemanticSearchItem item = new SemanticSearchItem();
                item.setLoaiDoiTuong("DETAI");
                item.setMaDoiTuong(dt.getMaDeTai());
                item.setMaDeTai(dt.getMaDeTai());
                item.setTieuDe(dt.getTenDeTai());
                item.setMoTaNgan("GVHD: " + safe(dt.getTenGvhd()) + " • Lĩnh vực: " + safe(dt.getLinhVuc()));
                item.setSimilarityScore(Math.round(score * 1000.0) / 1000.0);
                item.setChiTiet(dt);
                items.add(item);
            }
        }
        return items;
    }

    private KetQuaDoanVan timDoanVanKhopNhat(Long taiLieuId, double[] queryVec, int expectedDim, double baseScore) {
        double bestScore = baseScore;
        String matchedSnippet = null;
        List<VectorIndex> chunkVectors = vectorIndexRepository
                .findByLoaiDoiTuongAndMaDoiTuongStartingWith("TAILIEU_CHUNK", taiLieuId + "#chunk_");
        for (VectorIndex chunkIdx : chunkVectors) {
            double[] chunkVec = embeddingService.fromJson(chunkIdx.getEmbeddingJson());
            if (chunkVec.length != expectedDim) continue;
            double chunkScore = embeddingService.cosineSimilarity(queryVec, chunkVec);
            if (chunkScore > bestScore) {
                bestScore = chunkScore;
                matchedSnippet = abbreviate(chunkIdx.getVanBanNguon(), 140);
            }
        }
        return new KetQuaDoanVan(bestScore, matchedSnippet);
    }

    private List<SemanticSearchItem> timTaiLieu(Map<String, DeTaiClientDTO> topicMap, double[] queryVec,
                                                int expectedDim, String authRole, String authMaDinhDanh) {
        List<SemanticSearchItem> items = new ArrayList<>();
        try {
            ApiResponse<List<TaiLieuClientDTO>> tlRes = storageClient.getVisibleDocuments(authRole, authMaDinhDanh);
            if (tlRes == null || tlRes.getData() == null) return items;
            for (TaiLieuClientDTO tl : tlRes.getData()) {
                if ("CHI_MINH_TOI".equalsIgnoreCase(tl.getCheDoXem())) continue;
                DeTaiClientDTO topic = topicMap.get(tl.getMaDeTai());
                VectorIndex metaIdx = upsertVector("TAILIEU", String.valueOf(tl.getId()), tl.getMaDeTai(),
                        tl.getTenFile(), buildDocumentSourceText(tl, topic), expectedDim);
                double metaScore = embeddingService.cosineSimilarity(queryVec, embeddingService.fromJson(metaIdx.getEmbeddingJson()));
                KetQuaDoanVan match = timDoanVanKhopNhat(tl.getId(), queryVec, expectedDim, metaScore);
                if (match.diemCaoNhat() > 0.05) {
                    SemanticSearchItem item = new SemanticSearchItem();
                    item.setLoaiDoiTuong("TAILIEU");
                    item.setMaDoiTuong(String.valueOf(tl.getId()));
                    item.setMaDeTai(tl.getMaDeTai());
                    item.setTieuDe(tl.getTenFile());
                    String baseMeta = "Đề tài: " + tl.getMaDeTai() + " • Loại: " + safe(tl.getLoaiTaiLieu())
                            + " • Chế độ: " + safe(tl.getCheDoXem());
                    item.setMoTaNgan(match.doanKhop() != null ? baseMeta + " • Đoạn khớp: \"" + match.doanKhop() + "\"" : baseMeta);
                    item.setSimilarityScore(Math.round(match.diemCaoNhat() * 1000.0) / 1000.0);
                    item.setChiTiet(tl);
                    items.add(item);
                }
            }
        } catch (Exception e) {
            log.warn("Lỗi lấy danh sách tài liệu từ storage-service: {}", e.getMessage());
        }
        return items;
    }

    @Override
    public List<SemanticSearchItem> semanticSearch(SemanticSearchRequest req, String authRole, String authMaDinhDanh) {
        if (authMaDinhDanh == null || authMaDinhDanh.isBlank()) {
            throw new SecurityException("Bạn cần đăng nhập để sử dụng tính năng Tìm kiếm ngữ nghĩa AI");
        }
        if (req == null || req.getQuery() == null || req.getQuery().isBlank()) {
            throw new IllegalArgumentException("Từ khóa tìm kiếm ngữ nghĩa không được để trống");
        }
        String targetLoai = req.getLoai() != null ? req.getLoai().trim().toUpperCase(Locale.ROOT) : "ALL";
        int topK = req.getTopK() != null && req.getTopK() > 0 ? Math.min(req.getTopK(), 50) : 10;

        double[] queryVec = embeddingService.embedText(req.getQuery());
        int expectedDim = queryVec.length;
        Map<String, DeTaiClientDTO> topicMap = layMapDeTai();

        List<SemanticSearchItem> results = new ArrayList<>();
        if ("ALL".equals(targetLoai) || "DETAI".equals(targetLoai)) {
            results.addAll(timDeTai(topicMap.values(), queryVec, expectedDim));
        }
        if ("ALL".equals(targetLoai) || "TAILIEU".equals(targetLoai)) {
            results.addAll(timTaiLieu(topicMap, queryVec, expectedDim, authRole, authMaDinhDanh));
        }
        results.sort(Comparator.comparingDouble(SemanticSearchItem::getSimilarityScore).reversed());
        return results.size() > topK ? results.subList(0, topK) : results;
    }

    private List<TinNhanClientDTO> layTinNhanChuaDoc(String maDeTai, String authRole, String authMaDinhDanh) {
        try {
            ApiResponse<List<TinNhanClientDTO>> res = chatClient.getUnreadMessages(maDeTai, authRole, authMaDinhDanh);
            return res != null && res.getData() != null ? res.getData() : List.of();
        } catch (FeignException.Forbidden e) {
            throw new SecurityException("Bạn không có quyền xem phòng chat của đề tài " + maDeTai);
        } catch (FeignException.NotFound e) {
            throw new IllegalArgumentException("Không tìm thấy đề tài: " + maDeTai);
        } catch (Exception e) {
            throw new IllegalStateException("Không thể kết nối chat-service để lấy tin chưa đọc: " + e.getMessage());
        }
    }

    private TomTatChatResponse taoKetQuaTomTat(String maDeTai, int soTin, Long denMsgId,
                                               String noiDung, String nguon, LocalDateTime thoiGian) {
        TomTatChatResponse resp = new TomTatChatResponse();
        resp.setMaDeTai(maDeTai);
        resp.setSoTinChuaDoc(soTin);
        resp.setDenMsgId(denMsgId);
        resp.setNoiDungTomTat(noiDung);
        resp.setNguonXuLy(nguon);
        resp.setThoiGianTao(thoiGian);
        return resp;
    }

    @Override
    public TomTatChatResponse summarizeUnreadChat(String maDeTai, String authRole, String authMaDinhDanh) {
        if (authMaDinhDanh == null || authMaDinhDanh.isBlank()) {
            throw new SecurityException("Bạn cần đăng nhập để sử dụng AI tóm tắt tin nhắn");
        }
        List<TinNhanClientDTO> unread = layTinNhanChuaDoc(maDeTai, authRole, authMaDinhDanh);
        if (unread.isEmpty()) {
            return taoKetQuaTomTat(maDeTai, 0, 0L,
                    "Hiện tại bạn không có tin nhắn chưa đọc nào trong phòng chat đề tài " + maDeTai + ".",
                    "NONE", LocalDateTime.now());
        }

        Long maxMsgId = unread.get(unread.size() - 1).getId();
        Optional<TomTatChat> cachedOpt = tomTatChatRepository
                .findTopByMaDeTaiAndMaNguoiDungAndDenMsgIdOrderByNgayTaoDesc(maDeTai, authMaDinhDanh, maxMsgId);
        if (cachedOpt.isPresent()) {
            TomTatChat cached = cachedOpt.get();
            return taoKetQuaTomTat(maDeTai, cached.getSoTinNhan(), cached.getDenMsgId(),
                    cached.getNoiDungTomTat(), "CACHE", cached.getNgayTao());
        }

        ChatSummaryService.SummaryResult summaryResult = chatSummaryService.summarize(maDeTai, unread);
        TomTatChat saved = new TomTatChat();
        saved.setMaDeTai(maDeTai);
        saved.setMaNguoiDung(authMaDinhDanh);
        saved.setDenMsgId(maxMsgId);
        saved.setSoTinNhan(unread.size());
        saved.setNoiDungTomTat(summaryResult.text());
        saved = tomTatChatRepository.save(saved);

        return taoKetQuaTomTat(maDeTai, unread.size(), maxMsgId,
                summaryResult.text(), summaryResult.source(), saved.getNgayTao());
    }

    private int indexDocumentChunks(TaiLieuClientDTO tl, String authRole, String authMaDinhDanh, int expectedDim) {
        if (tl == null || tl.getId() == null) {
            return 0;
        }
        String prefix = tl.getId() + "#chunk_";
        try {
            byte[] fileBytes = storageClient.downloadFileBytes(tl.getId(), authRole, authMaDinhDanh);
            List<TextSegment> chunks = chunkingService.parseAndSplit(fileBytes, tl.getTenFile());
            int indexed = 0;
            for (int i = 0; i < chunks.size(); i++) {
                String chunkText = chunks.get(i).text();
                if (chunkText != null && !chunkText.isBlank()) {
                    upsertVector("TAILIEU_CHUNK", prefix + (i + 1), tl.getMaDeTai(), tl.getTenFile(), chunkText, expectedDim);
                    indexed++;
                }
            }
            return indexed;
        } catch (Exception e) {
            log.warn("Không thể tải nội dung file {} từ storage-service: {}", tl.getId(), e.getMessage());
            return 0;
        }
    }

    private String abbreviate(String text, int maxLen) {
        if (text == null) return "";
        String clean = text.replaceAll("\\s+", " ").trim();
        return clean.length() <= maxLen ? clean : clean.substring(0, maxLen) + "...";
    }

    private String safe(String s) {
        return s != null ? s : "";
    }
}
