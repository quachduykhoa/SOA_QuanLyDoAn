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
import java.util.stream.Collectors;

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

    private VectorIndex upsertVector(String loai, String maDoiTuong, String maDeTai, String tieuDe, String sourceText) {
        Optional<VectorIndex> existingOpt = vectorIndexRepository.findByLoaiDoiTuongAndMaDoiTuong(loai, maDoiTuong);
        if (existingOpt.isPresent()) {
            VectorIndex existing = existingOpt.get();
            if (sourceText.equals(existing.getVanBanNguon())) {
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
        String members = dt.getThanhVienList() != null
                ? dt.getThanhVienList().stream()
                        .map(m -> (m.getHoTen() != null ? m.getHoTen() : "") + " " + (m.getMaSv() != null ? m.getMaSv() : ""))
                        .collect(Collectors.joining(", "))
                : "";
        return String.join(" | ",
                safe(dt.getMaDeTai()),
                safe(dt.getTenDeTai()),
                safe(dt.getMoTa()),
                safe(dt.getLinhVuc()),
                safe(dt.getTenGvhd()),
                members);
    }

    private String buildDocumentSourceText(TaiLieuClientDTO tl, DeTaiClientDTO topic) {
        String topicTitle = topic != null ? safe(topic.getTenDeTai()) : "";
        String topicField = topic != null ? safe(topic.getLinhVuc()) : "";
        return String.join(" | ",
                safe(tl.getTenFile()).replace('_', ' '),
                safe(tl.getLoaiTaiLieu()).replace('_', ' '),
                safe(tl.getMaDeTai()),
                topicTitle,
                topicField,
                safe(tl.getNguoiUpload()));
    }

    @Override
    @Transactional
    public int reindexAll(String authRole, String authMaDinhDanh) {
        int count = 0;
        Map<String, DeTaiClientDTO> topicMap = new HashMap<>();
        try {
            ApiResponse<List<DeTaiClientDTO>> dtRes = deTaiClient.getAllDeTai();
            if (dtRes != null && dtRes.getData() != null) {
                for (DeTaiClientDTO dt : dtRes.getData()) {
                    topicMap.put(dt.getMaDeTai(), dt);
                    upsertVector("DETAI", dt.getMaDeTai(), dt.getMaDeTai(), dt.getTenDeTai(), buildTopicSourceText(dt));
                    count++;
                }
            }
        } catch (Exception e) {
            log.warn("Không thể đồng bộ đề tài khi reindex: {}", e.getMessage());
        }

        try {
            ApiResponse<List<TaiLieuClientDTO>> tlRes = storageClient.getVisibleDocuments(authRole, authMaDinhDanh);
            if (tlRes != null && tlRes.getData() != null) {
                for (TaiLieuClientDTO tl : tlRes.getData()) {
                    DeTaiClientDTO topic = topicMap.get(tl.getMaDeTai());
                    upsertVector("TAILIEU", String.valueOf(tl.getId()), tl.getMaDeTai(), tl.getTenFile(),
                            buildDocumentSourceText(tl, topic));
                    count++;
                    count += indexDocumentChunks(tl, authRole, authMaDinhDanh, true);
                }
            }
        } catch (Exception e) {
            log.warn("Không thể đồng bộ tài liệu khi reindex: {}", e.getMessage());
        }
        return count;
    }

    @Override
    @Transactional
    public List<SemanticSearchItem> semanticSearch(SemanticSearchRequest req, String authRole, String authMaDinhDanh) {
        if (req == null || req.getQuery() == null || req.getQuery().isBlank()) {
            throw new IllegalArgumentException("Từ khóa tìm kiếm ngữ nghĩa không được để trống");
        }
        String targetLoai = req.getLoai() != null ? req.getLoai().trim().toUpperCase(Locale.ROOT) : "ALL";
        int topK = req.getTopK() != null && req.getTopK() > 0 ? Math.min(req.getTopK(), 50) : 10;

        double[] queryVec = embeddingService.embedText(req.getQuery());
        List<SemanticSearchItem> results = new ArrayList<>();

        Map<String, DeTaiClientDTO> topicMap = new HashMap<>();
        try {
            ApiResponse<List<DeTaiClientDTO>> dtRes = deTaiClient.getAllDeTai();
            if (dtRes != null && dtRes.getData() != null) {
                for (DeTaiClientDTO dt : dtRes.getData()) {
                    topicMap.put(dt.getMaDeTai(), dt);
                    if ("ALL".equals(targetLoai) || "DETAI".equals(targetLoai)) {
                        VectorIndex idx = upsertVector("DETAI", dt.getMaDeTai(), dt.getMaDeTai(), dt.getTenDeTai(),
                                buildTopicSourceText(dt));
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
                            results.add(item);
                        }
                    }
                }
            }
        } catch (Exception e) {
            log.warn("Lỗi lấy danh sách đề tài từ detai-service: {}", e.getMessage());
        }

        if ("ALL".equals(targetLoai) || "TAILIEU".equals(targetLoai)) {
            try {
                // Storage-service chỉ trả các tài liệu mà user hiện tại có quyền xem (CONG_KHAI / Nhóm / CHI_DINH)
                ApiResponse<List<TaiLieuClientDTO>> tlRes = storageClient.getVisibleDocuments(authRole, authMaDinhDanh);
                if (tlRes != null && tlRes.getData() != null) {
                    for (TaiLieuClientDTO tl : tlRes.getData()) {
                        DeTaiClientDTO topic = topicMap.get(tl.getMaDeTai());
                        VectorIndex metaIdx = upsertVector("TAILIEU", String.valueOf(tl.getId()), tl.getMaDeTai(),
                                tl.getTenFile(), buildDocumentSourceText(tl, topic));
                        double bestScore = embeddingService.cosineSimilarity(queryVec, embeddingService.fromJson(metaIdx.getEmbeddingJson()));
                        String matchedSnippet = null;

                        indexDocumentChunks(tl, authRole, authMaDinhDanh, false);
                        List<VectorIndex> chunkVectors = vectorIndexRepository
                                .findByLoaiDoiTuongAndMaDoiTuongStartingWith("TAILIEU_CHUNK", tl.getId() + "#chunk_");
                        for (VectorIndex chunkIdx : chunkVectors) {
                            double chunkScore = embeddingService.cosineSimilarity(queryVec, embeddingService.fromJson(chunkIdx.getEmbeddingJson()));
                            if (chunkScore > bestScore) {
                                bestScore = chunkScore;
                                matchedSnippet = abbreviate(chunkIdx.getVanBanNguon(), 140);
                            }
                        }

                        if (bestScore > 0.05) {
                            SemanticSearchItem item = new SemanticSearchItem();
                            item.setLoaiDoiTuong("TAILIEU");
                            item.setMaDoiTuong(String.valueOf(tl.getId()));
                            item.setMaDeTai(tl.getMaDeTai());
                            item.setTieuDe(tl.getTenFile());
                            String baseMeta = "Đề tài: " + tl.getMaDeTai() + " • Loại: " + safe(tl.getLoaiTaiLieu())
                                    + " • Chế độ: " + safe(tl.getCheDoXem());
                            item.setMoTaNgan(matchedSnippet != null ? baseMeta + " • Đoạn khớp: \"" + matchedSnippet + "\"" : baseMeta);
                            item.setSimilarityScore(Math.round(bestScore * 1000.0) / 1000.0);
                            item.setChiTiet(tl);
                            results.add(item);
                        }
                    }
                }
            } catch (Exception e) {
                log.warn("Lỗi lấy danh sách tài liệu từ storage-service: {}", e.getMessage());
            }
        }

        results.sort(Comparator.comparingDouble(SemanticSearchItem::getSimilarityScore).reversed());
        return results.size() > topK ? results.subList(0, topK) : results;
    }

    @Override
    @Transactional
    public TomTatChatResponse summarizeUnreadChat(String maDeTai, String authRole, String authMaDinhDanh) {
        if (authMaDinhDanh == null || authMaDinhDanh.isBlank()) {
            throw new SecurityException("Bạn cần đăng nhập để sử dụng AI tóm tắt tin nhắn");
        }
        List<TinNhanClientDTO> unread;
        try {
            ApiResponse<List<TinNhanClientDTO>> res = chatClient.getUnreadMessages(maDeTai, authRole, authMaDinhDanh);
            unread = res != null && res.getData() != null ? res.getData() : List.of();
        } catch (FeignException.Forbidden e) {
            throw new SecurityException("Bạn không có quyền xem phòng chat của đề tài " + maDeTai);
        } catch (FeignException.NotFound e) {
            throw new IllegalArgumentException("Không tìm thấy đề tài: " + maDeTai);
        } catch (Exception e) {
            throw new IllegalStateException("Không thể kết nối chat-service để lấy tin chưa đọc: " + e.getMessage());
        }

        if (unread.isEmpty()) {
            TomTatChatResponse empty = new TomTatChatResponse();
            empty.setMaDeTai(maDeTai);
            empty.setSoTinChuaDoc(0);
            empty.setDenMsgId(0L);
            empty.setNoiDungTomTat("Hiện tại bạn không có tin nhắn chưa đọc nào trong phòng chat đề tài " + maDeTai + ".");
            empty.setNguonXuLy("NONE");
            empty.setThoiGianTao(LocalDateTime.now());
            return empty;
        }

        Long maxMsgId = unread.get(unread.size() - 1).getId();
        Optional<TomTatChat> cachedOpt = tomTatChatRepository
                .findTopByMaDeTaiAndMaNguoiDungAndDenMsgIdOrderByNgayTaoDesc(maDeTai, authMaDinhDanh, maxMsgId);
        if (cachedOpt.isPresent()) {
            TomTatChat cached = cachedOpt.get();
            TomTatChatResponse resp = new TomTatChatResponse();
            resp.setMaDeTai(maDeTai);
            resp.setSoTinChuaDoc(cached.getSoTinNhan());
            resp.setDenMsgId(cached.getDenMsgId());
            resp.setNoiDungTomTat(cached.getNoiDungTomTat());
            resp.setNguonXuLy("CACHE");
            resp.setThoiGianTao(cached.getNgayTao());
            return resp;
        }

        ChatSummaryService.SummaryResult summaryResult = chatSummaryService.summarize(maDeTai, unread);
        String summaryText = summaryResult.text();
        String source = summaryResult.source();

        TomTatChat saved = new TomTatChat();
        saved.setMaDeTai(maDeTai);
        saved.setMaNguoiDung(authMaDinhDanh);
        saved.setDenMsgId(maxMsgId);
        saved.setSoTinNhan(unread.size());
        saved.setNoiDungTomTat(summaryText);
        saved = tomTatChatRepository.save(saved);

        TomTatChatResponse resp = new TomTatChatResponse();
        resp.setMaDeTai(maDeTai);
        resp.setSoTinChuaDoc(unread.size());
        resp.setDenMsgId(maxMsgId);
        resp.setNoiDungTomTat(summaryText);
        resp.setNguonXuLy(source);
        resp.setThoiGianTao(saved.getNgayTao());
        return resp;
    }

    private int indexDocumentChunks(TaiLieuClientDTO tl, String authRole, String authMaDinhDanh, boolean forceReindex) {
        if (tl == null || tl.getId() == null) {
            return 0;
        }
        String prefix = tl.getId() + "#chunk_";
        if (!forceReindex && !vectorIndexRepository.findByLoaiDoiTuongAndMaDoiTuongStartingWith("TAILIEU_CHUNK", prefix).isEmpty()) {
            return 0;
        }
        try {
            byte[] fileBytes = storageClient.downloadFileBytes(tl.getId(), authRole, authMaDinhDanh);
            List<TextSegment> chunks = chunkingService.parseAndSplit(fileBytes, tl.getTenFile());
            int indexed = 0;
            for (int i = 0; i < chunks.size(); i++) {
                String chunkText = chunks.get(i).text();
                if (chunkText != null && !chunkText.isBlank()) {
                    upsertVector("TAILIEU_CHUNK", prefix + (i + 1), tl.getMaDeTai(), tl.getTenFile(), chunkText);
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
