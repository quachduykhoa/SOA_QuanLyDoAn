package com.soa.ai.service;

import com.soa.ai.dto.AiDTOs.TinNhanClientDTO;
import dev.langchain4j.model.chat.ChatLanguageModel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class ChatSummaryService {

    private static final Logger log = LoggerFactory.getLogger(ChatSummaryService.class);

    public record SummaryResult(String text, String source) {}

    private final Optional<ChatLanguageModel> geminiChatModel;
    private final VectorEmbeddingService embeddingService;

    public ChatSummaryService(Optional<ChatLanguageModel> geminiChatModel,
                              VectorEmbeddingService embeddingService) {
        this.geminiChatModel = geminiChatModel;
        this.embeddingService = embeddingService;
    }

    public SummaryResult summarize(String maDeTai, List<TinNhanClientDTO> messages) {
        if (geminiChatModel.isPresent()) {
            String remote = tryGeminiSummary(geminiChatModel.get(), maDeTai, messages);
            if (remote != null && !remote.isBlank()) {
                return new SummaryResult(remote, "GEMINI_AI");
            }
        }
        return new SummaryResult(buildLocalStructuredSummary(maDeTai, messages), "LOCAL_EXTRACTIVE");
    }

    private String tryGeminiSummary(ChatLanguageModel model, String maDeTai, List<TinNhanClientDTO> messages) {
        try {
            String transcript = messages.stream()
                    .map(m -> String.format("[%s - %s]: %s", safe(m.getVaiTro()), safe(m.getTenNguoiGui()), safe(m.getNoiDung())))
                    .collect(Collectors.joining("\n"));
            String prompt = "Hãy tóm tắt ngắn gọn bằng tiếng Việt đoạn hội thoại chưa đọc dưới đây của nhóm NCKH đề tài "
                    + maDeTai + " theo đúng 3 gạch đầu dòng rõ ràng:\n"
                    + "1) Nội dung chính đã trao đổi\n"
                    + "2) Công việc / Deadline mới được thống nhất\n"
                    + "3) Câu hỏi / Vấn đề đang chờ phản hồi\n\nHội thoại:\n" + transcript;

            String generated = model.generate(prompt);
            return generated != null ? generated.trim() : null;
        } catch (Exception e) {
            log.warn("LangChain4j Gemini summary fallback to local extractive summary: {}", e.getMessage());
            return null;
        }
    }

    private String buildLocalStructuredSummary(String maDeTai, List<TinNhanClientDTO> messages) {
        List<String> actionItems = new ArrayList<>();
        List<String> questions = new ArrayList<>();
        List<String> highlights = new ArrayList<>();

        for (TinNhanClientDTO m : messages) {
            String content = safe(m.getNoiDung());
            String norm = embeddingService.normalizeVietnamese(content);
            String speaker = safe(m.getTenNguoiGui()) + " (" + safe(m.getVaiTro()) + ")";

            if (content.contains("?") || norm.contains("nho thay") || norm.contains("nho co")
                    || norm.contains("duyet") || norm.contains("kiem tra") || norm.contains("duoc khong")) {
                questions.add("- " + speaker + ": " + content);
            }
            if (norm.contains("nop") || norm.contains("hoan thanh") || norm.contains("deadline")
                    || norm.contains("truoc thu") || norm.contains("tuan nay") || norm.contains("lam phan")
                    || norm.contains("thiet ke") || norm.contains("bao cao")) {
                actionItems.add("- " + speaker + ": " + content);
            }
            highlights.add("- " + speaker + ": " + content);
        }

        StringBuilder sb = new StringBuilder();
        sb.append("📌 Tóm tắt ").append(messages.size()).append(" tin nhắn chưa đọc (Đề tài ").append(maDeTai).append("):\n\n");
        sb.append("1. Nội dung chính đã trao đổi:\n");
        int limit = Math.min(highlights.size(), 5);
        for (int i = highlights.size() - limit; i < highlights.size(); i++) {
            sb.append(highlights.get(i)).append("\n");
        }
        sb.append("\n2. Công việc / Deadline được nhắc tới:\n");
        if (actionItems.isEmpty()) {
            sb.append("- Không ghi nhận deadline cụ thể mới.\n");
        } else {
            actionItems.forEach(a -> sb.append(a).append("\n"));
        }
        sb.append("\n3. Câu hỏi / Vấn đề đang chờ phản hồi:\n");
        if (questions.isEmpty()) {
            sb.append("- Không có câu hỏi tồn đọng.\n");
        } else {
            questions.forEach(q -> sb.append(q).append("\n"));
        }
        return sb.toString().trim();
    }

    private String safe(String s) {
        return s != null ? s : "";
    }
}
