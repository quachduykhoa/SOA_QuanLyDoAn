package com.soa.ai.config;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.chat.ChatLanguageModel;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.googleai.GoogleAiGeminiChatModel;
import dev.langchain4j.model.output.Response;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;
import java.util.List;
import java.util.Map;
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
        String trimmedKey = apiKey.trim();
        RestTemplate restTemplate = new RestTemplate();
        ObjectMapper objectMapper = new ObjectMapper();

        EmbeddingModel model = new EmbeddingModel() {
            @Override
            public Response<List<Embedding>> embedAll(List<TextSegment> textSegments) {
                List<Embedding> embeddings = textSegments.stream()
                        .map(seg -> embedSingle(seg.text()))
                        .toList();
                return Response.from(embeddings);
            }

            private Embedding embedSingle(String text) {
                try {
                    String url = "https://generativelanguage.googleapis.com/v1beta/models/text-embedding-004:embedContent?key="
                            + trimmedKey;
                    Map<String, Object> body = Map.of(
                            "model", "models/text-embedding-004",
                            "content", Map.of("parts", List.of(Map.of("text", text)))
                    );
                    HttpHeaders headers = new HttpHeaders();
                    headers.setContentType(MediaType.APPLICATION_JSON);
                    ResponseEntity<String> resp = restTemplate.postForEntity(url, new HttpEntity<>(body, headers), String.class);
                    if (resp.getStatusCode().is2xxSuccessful() && resp.getBody() != null) {
                        JsonNode values = objectMapper.readTree(resp.getBody()).path("embedding").path("values");
                        if (values.isArray() && !values.isEmpty()) {
                            float[] vec = new float[values.size()];
                            for (int i = 0; i < values.size(); i++) {
                                vec[i] = (float) values.get(i).asDouble();
                            }
                            return Embedding.from(vec);
                        }
                    }
                } catch (Exception e) {
                    throw new IllegalStateException("Gemini embedding failed: " + e.getMessage(), e);
                }
                throw new IllegalStateException("Gemini embedding returned empty vector");
            }
        };
        return Optional.of(model);
    }
}
