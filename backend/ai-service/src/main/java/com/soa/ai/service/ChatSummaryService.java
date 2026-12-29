package com.soa.ai.service;

import com.soa.ai.dto.AiDTOs.TinNhanClientDTO;
import com.soa.ai.helper.ChatSummaryHelper;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatLanguageModel;
import dev.langchain4j.model.output.Response;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class ChatSummaryService {

    private static final Logger log = LoggerFactory.getLogger(ChatSummaryService.class);

    public record SummaryResult(String text, String source) {}

    private final Optional<ChatLanguageModel> geminiChatModel;
    private final ChatSummaryHelper chatSummaryHelper;

    public ChatSummaryService(Optional<ChatLanguageModel> geminiChatModel) {
        this.geminiChatModel = geminiChatModel;
        this.chatSummaryHelper = new ChatSummaryHelper();
    }

    public SummaryResult summarize(String maDeTai, List<TinNhanClientDTO> messages) {
        if (geminiChatModel.isPresent()) {
            String remote = tryGeminiSummary(geminiChatModel.get(), maDeTai, messages);
            if (remote != null && !remote.isBlank()) {
                return new SummaryResult(remote, "GEMINI_AI");
            }
        }
        String local = chatSummaryHelper.buildLocalSummary(maDeTai, messages);
        return new SummaryResult(local, "LOCAL_EXTRACTIVE");
    }

    private String tryGeminiSummary(ChatLanguageModel model, String maDeTai, List<TinNhanClientDTO> messages) {
        try {
            String transcript = chatSummaryHelper.buildTranscript(messages);
            SystemMessage sys = SystemMessage.from(ChatSummaryHelper.SYSTEM_PROMPT);
            UserMessage user = UserMessage.from("Mã đề tài: " + maDeTai + "\n<transcript>\n" + transcript + "\n</transcript>");
            Response<AiMessage> res = model.generate(sys, user);
            return (res != null && res.content() != null && res.content().text() != null)
                    ? res.content().text().trim()
                    : null;
        } catch (Exception e) {
            log.warn("Gemini tóm tắt lỗi, chuyển sang tóm tắt cục bộ: {}", e.getMessage());
            return null;
        }
    }
}
