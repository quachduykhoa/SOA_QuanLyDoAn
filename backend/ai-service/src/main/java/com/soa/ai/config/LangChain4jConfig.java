package com.soa.ai.config;

import dev.langchain4j.model.chat.ChatLanguageModel;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.googleai.GoogleAiGeminiChatModel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;
import java.util.Optional;

@Configuration
public class LangChain4jConfig {

    private static final Logger log = LoggerFactory.getLogger(LangChain4jConfig.class);

    @Bean
    public Optional<ChatLanguageModel> geminiChatModel(@Value("${app.ai.gemini-api-key:}") String apiKey) {
        if (apiKey == null || apiKey.isBlank()) {
            log.info("GEMINI_API_KEY chưa được cấu hình — ChatSummaryService dùng chế độ local extractive.");
            return Optional.empty();
        }
        ChatLanguageModel model = GoogleAiGeminiChatModel.builder()
                .apiKey(apiKey.trim())
                .modelName("gemini-2.0-flash")
                .temperature(0.2)
                .timeout(Duration.ofSeconds(30))
                .build();
        return Optional.of(model);
    }

    @Bean
    public Optional<EmbeddingModel> geminiEmbeddingModel(@Value("${app.ai.gemini-api-key:}") String apiKey) {
        if (apiKey == null || apiKey.isBlank()) {
            log.info("GEMINI_API_KEY chưa được cấu hình — VectorEmbeddingService dùng local 256-dim vector.");
            return Optional.empty();
        }
        return Optional.of(new GeminiEmbeddingClient(apiKey.trim()));
    }
}
