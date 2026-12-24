package com.soa.common.exception;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.soa.common.dto.ApiResponse;
import feign.FeignException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice
public class FeignGlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(FeignGlobalExceptionHandler.class);
    private static final ObjectMapper MAPPER = new ObjectMapper();

    @ExceptionHandler(FeignException.class)
    public ResponseEntity<ApiResponse<Void>> handleFeign(FeignException ex) {
        log.warn("Upstream Feign error (status={}): {}", ex.status(), ex.getMessage());
        String upstreamMsg = extractMessage(ex.contentUTF8());
        HttpStatus status = HttpStatus.resolve(ex.status());
        if (status != null && status.is4xxClientError()) {
            return GlobalExceptionHandler.error(status,
                    GlobalExceptionHandler.safe(upstreamMsg, "Dịch vụ liên quan từ chối yêu cầu."));
        }
        return GlobalExceptionHandler.error(HttpStatus.BAD_GATEWAY,
                "Dịch vụ nội bộ liên quan tạm thời không phản hồi. Vui lòng thử lại sau.");
    }

    private String extractMessage(String body) {
        if (body == null || body.isBlank()) {
            return null;
        }
        try {
            JsonNode node = MAPPER.readTree(body);
            if (node.hasNonNull("message")) {
                return node.get("message").asText();
            }
        } catch (Exception ignored) {
        }
        return null;
    }
}
