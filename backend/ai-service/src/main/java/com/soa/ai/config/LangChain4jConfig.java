package com.soa.ai.config;

import dev.langchain4j.model.chat.ChatLanguageModel;
import dev.langchain4j.model.googleai.GoogleAiGeminiChatModel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

@Configuration
public class LangChain4jConfig {

    private static final Logger log = LoggerFactory.getLogger(LangChain4jConfig.class);

    @Bean
    public ChatLanguageModel geminiChatModel(
            @Value("${app.ai.gemini-api-key:}") String apiKey,
            @Value("${app.ai.gemini-model:gemini-flash-lite-latest}") String modelName) {
        if (apiKey == null || apiKey.isBlank()) {
            log.info("GEMINI_API_KEY chưa được cấu hình — ChatSummaryService dùng chế độ local extractive.");
            return null;
        }
        log.info("Đã kích hoạt Gemini ChatLanguageModel ({})", modelName.trim());
        return GoogleAiGeminiChatModel.builder()
                .apiKey(apiKey.trim())
                .modelName(modelName.trim())
                .temperature(0.2)
                .timeout(Duration.ofSeconds(30))
                .build();
    }
}
