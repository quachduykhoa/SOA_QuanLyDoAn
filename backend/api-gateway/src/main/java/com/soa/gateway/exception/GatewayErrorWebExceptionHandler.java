package com.soa.gateway.exception;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.web.reactive.error.ErrorWebExceptionHandler;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;

@Component
@Order(-2)
public class GatewayErrorWebExceptionHandler implements ErrorWebExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GatewayErrorWebExceptionHandler.class);

    @Override
    public Mono<Void> handle(ServerWebExchange exchange, Throwable ex) {
        if (exchange.getResponse().isCommitted()) {
            return Mono.error(ex);
        }

        HttpStatusCode statusCode = HttpStatus.SERVICE_UNAVAILABLE;
        String message = "Dịch vụ xử lý đang bận hoặc tạm thời chưa sẵn sàng. Vui lòng thử lại sau ít giây.";

        if (ex instanceof ResponseStatusException rse) {
            statusCode = rse.getStatusCode();
            int code = statusCode.value();
            if (code == 404) {
                message = "Không tìm thấy đường dẫn chức năng yêu cầu.";
            } else if (code == 405) {
                message = "Phương thức gửi yêu cầu không được hỗ trợ tại đường dẫn này.";
            } else if (code == 400) {
                message = "Yêu cầu gửi lên không hợp lệ.";
            } else if (code >= 500) {
                message = "Hệ thống đang gặp sự cố kết nối đến dịch vụ xử lý. Vui lòng thử lại sau.";
            }
        }

        log.warn("Gateway error on {} {}: {} - {}",
                exchange.getRequest().getMethod(),
                exchange.getRequest().getURI().getPath(),
                statusCode.value(),
                ex.getMessage());

        exchange.getResponse().setStatusCode(statusCode);
        exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_JSON);
        String safeMsg = message.replace("\\", "\\\\").replace("\"", "\\\"");
        String body = "{\"success\":false,\"message\":\"" + safeMsg + "\",\"data\":null}";
        DataBuffer buffer = exchange.getResponse().bufferFactory().wrap(body.getBytes(StandardCharsets.UTF_8));
        return exchange.getResponse().writeWith(Mono.just(buffer));
    }
}
