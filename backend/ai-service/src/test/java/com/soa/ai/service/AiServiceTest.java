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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AiServiceTest {

    @Mock private VectorIndexRepository vectorIndexRepository;
    @Mock private TomTatChatRepository tomTatChatRepository;
    @Mock private DeTaiClient deTaiClient;
    @Mock private StorageClient storageClient;
    @Mock private ChatClient chatClient;

    private VectorEmbeddingService embeddingService;
    private DocumentChunkingService chunkingService;
    private ChatSummaryService chatSummaryService;
    private AiService aiService;

    @BeforeEach
    void setUp() {
        embeddingService = new VectorEmbeddingService();
        chunkingService = new DocumentChunkingService();
        chatSummaryService = new ChatSummaryService(Optional.empty());
        aiService = new AiService(vectorIndexRepository, tomTatChatRepository, embeddingService,
                chunkingService, chatSummaryService, deTaiClient, storageClient, chatClient);
    }

    @Test
    void semanticSearchCosineRanksMatchingConceptHighest() {
        DeTaiClientDTO dt1 = new DeTaiClientDTO();
        dt1.setMaDeTai("DT01");
        dt1.setTenDeTai("Ứng dụng cảm biến thông minh trong nông nghiệp");
        dt1.setLinhVuc("IoT");
        dt1.setTenGvhd("TS. Hùng");

        DeTaiClientDTO dt2 = new DeTaiClientDTO();
        dt2.setMaDeTai("DT02");
        dt2.setTenDeTai("Phát triển mô hình Deep Learning phân loại bệnh lá lúa");
        dt2.setLinhVuc("Trí tuệ nhân tạo");
        dt2.setTenGvhd("PGS.TS. Lan");

        when(deTaiClient.getAllDeTai()).thenReturn(ApiResponse.ok(List.of(dt1, dt2)));
        when(vectorIndexRepository.findByLoaiDoiTuongAndMaDoiTuong(any(), any())).thenReturn(Optional.empty());
        when(vectorIndexRepository.save(any(VectorIndex.class))).thenAnswer(inv -> inv.getArgument(0));

        SemanticSearchRequest req = new SemanticSearchRequest();
        req.setQuery("tri tue nhan tao hoc sau");
        req.setLoai("DETAI");
        req.setTopK(5);

        List<SemanticSearchItem> results = aiService.semanticSearch(req, "SINH_VIEN", "SV001");
        assertFalse(results.isEmpty());
        assertEquals("DT02", results.get(0).getMaDeTai());
        assertTrue(results.get(0).getSimilarityScore() > 0.1);
    }

    @Test
    void summarizeUnreadChatProducesStructuredSummary() {
        TinNhanClientDTO m1 = new TinNhanClientDTO();
        m1.setId(10L);
        m1.setTenNguoiGui("TS. Hùng");
        m1.setVaiTro("GIANG_VIEN");
        m1.setNoiDung("Các em nộp báo cáo tiến độ trước thứ 6 nhé.");

        TinNhanClientDTO m2 = new TinNhanClientDTO();
        m2.setId(11L);
        m2.setTenNguoiGui("Võ Đại Lộc");
        m2.setVaiTro("SINH_VIEN");
        m2.setNoiDung("Thầy kiểm tra giúp em phần API Gateway được không ạ?");

        when(chatClient.getUnreadMessages("DT01", "SINH_VIEN", "SV001"))
                .thenReturn(ApiResponse.ok(List.of(m1, m2)));
        when(tomTatChatRepository.findTopByMaDeTaiAndMaNguoiDungAndDenMsgIdOrderByNgayTaoDesc("DT01", "SV001", 11L))
                .thenReturn(Optional.empty());
        when(tomTatChatRepository.save(any(TomTatChat.class))).thenAnswer(inv -> inv.getArgument(0));

        TomTatChatResponse resp = aiService.summarizeUnreadChat("DT01", "SINH_VIEN", "SV001");
        assertEquals(2, resp.getSoTinChuaDoc());
        assertEquals(11L, resp.getDenMsgId());
        assertTrue(resp.getNoiDungTomTat().contains("1. Nội dung chính"));
        assertTrue(resp.getNoiDungTomTat().contains("2. Công việc / Deadline"));
        assertTrue(resp.getNoiDungTomTat().contains("3. Câu hỏi / Vấn đề"));
    }

    @Test
    void documentChunkingExtractsAndSearchesFileContent() {
        String sampleText = "Hệ thống sử dụng cảm biến độ ẩm đất ESP32 kết hợp kiến trúc microservices.";
        var chunks = chunkingService.parseAndSplit(sampleText.getBytes(java.nio.charset.StandardCharsets.UTF_8), "thuyet_minh.txt");
        assertFalse(chunks.isEmpty());
        assertTrue(chunks.get(0).text().contains("ESP32"));
    }

    @Test
    void reindexRequiresAdminAndSemanticSearchRequiresAuth() {
        assertThrows(SecurityException.class, () -> aiService.reindexAll("SINH_VIEN", "SV001"));
        assertThrows(SecurityException.class, () -> aiService.reindexAll("QUAN_LY", "QL01"));

        SemanticSearchRequest req = new SemanticSearchRequest();
        req.setQuery("IoT");
        assertThrows(SecurityException.class, () -> aiService.semanticSearch(req, "SINH_VIEN", ""));
    }
}
