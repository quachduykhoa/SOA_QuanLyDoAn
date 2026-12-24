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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.nio.charset.StandardCharsets;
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

    private AiService aiService;

    @BeforeEach
    void setUp() {
        VectorEmbeddingService embeddingService = new VectorEmbeddingService("", null);
        ChatSummaryService chatSummaryService = new ChatSummaryService(Optional.empty());
        aiService = new AiService(vectorIndexRepository, tomTatChatRepository, embeddingService,
                chatSummaryService, deTaiClient, storageClient, chatClient);
    }

    @Test
    void semanticSearchCosineRanksMatchingConceptHighest() {
        DeTaiClientDTO dt1 = new DeTaiClientDTO("DT01", "Ứng dụng cảm biến thông minh trong nông nghiệp", null, "IoT", null, null, "TS. Hùng", null, null, null);
        DeTaiClientDTO dt2 = new DeTaiClientDTO("DT02", "Phát triển mô hình Deep Learning phân loại bệnh lá lúa", null, "Trí tuệ nhân tạo", null, null, "PGS.TS. Lan", null, null, null);

        when(deTaiClient.getAllDeTai()).thenReturn(ApiResponse.ok(List.of(dt1, dt2)));
        when(vectorIndexRepository.findByLoaiDoiTuongAndMaDoiTuong(any(), any())).thenReturn(Optional.empty());
        when(vectorIndexRepository.save(any(VectorIndex.class))).thenAnswer(inv -> inv.getArgument(0));

        List<SemanticSearchItem> results = aiService.semanticSearch(
                new SemanticSearchRequest("tri tue nhan tao hoc sau", "DETAI", 5), "SINH_VIEN", "SV001");
        assertFalse(results.isEmpty());
        assertEquals("DT02", results.get(0).maDeTai());
        assertTrue(results.get(0).similarityScore() > 0.1);
    }

    @Test
    void summarizeUnreadChatProducesStructuredSummary() {
        TinNhanClientDTO m1 = new TinNhanClientDTO(10L, "DT01", null, "TS. Hùng", "GIANG_VIEN",
                "Các em nộp báo cáo tiến độ trước thứ 6 nhé.", null);
        TinNhanClientDTO m2 = new TinNhanClientDTO(11L, "DT01", null, "Nguyễn Minh Quân", "SINH_VIEN",
                "Thầy kiểm tra giúp em phần API Gateway được không ạ?", null);

        when(chatClient.getUnreadMessages("DT01", "SINH_VIEN", "SV001")).thenReturn(ApiResponse.ok(List.of(m1, m2)));
        when(tomTatChatRepository.findTopByMaDeTaiAndMaNguoiDungAndDenMsgIdOrderByNgayTaoDesc("DT01", "SV001", 11L))
                .thenReturn(Optional.empty());
        when(tomTatChatRepository.save(any(TomTatChat.class))).thenAnswer(inv -> inv.getArgument(0));

        TomTatChatResponse resp = aiService.summarizeUnreadChat("DT01", "SINH_VIEN", "SV001");
        assertEquals(2, resp.soTinChuaDoc());
        assertEquals(11L, resp.denMsgId());
        assertTrue(resp.noiDungTomTat().contains("1. Nội dung chính"));
        assertTrue(resp.noiDungTomTat().contains("2. Công việc / Deadline"));
        assertTrue(resp.noiDungTomTat().contains("3. Câu hỏi / Vấn đề"));
    }

    @Test
    void documentChunkingExtractsAndSearchesFileContent() {
        String sampleText = "Hệ thống sử dụng cảm biến độ ẩm đất ESP32 kết hợp kiến trúc microservices.";
        var chunks = aiService.parseAndSplitDocument(sampleText.getBytes(StandardCharsets.UTF_8), "thuyet_minh.txt");
        assertFalse(chunks.isEmpty());
        assertTrue(chunks.get(0).text().contains("ESP32"));
    }

    @Test
    void reindexRequiresAdminAndSemanticSearchRequiresAuth() {
        assertThrows(SecurityException.class, () -> aiService.reindexAll("SINH_VIEN", "SV001"));
        assertThrows(SecurityException.class, () -> aiService.reindexAll("QUAN_LY", "QL01"));
        assertThrows(SecurityException.class,
                () -> aiService.semanticSearch(new SemanticSearchRequest("IoT", null, null), "SINH_VIEN", ""));
    }
}
