package com.soa.gateway.exception;

import com.soa.gateway.security.GatewaySecurityConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.web.reactive.error.ErrorWebExceptionHandler;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

@Component
@Order(-2)
public class GatewayErrorWebExceptionHandler implements ErrorWebExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GatewayErrorWebExceptionHandler.class);

    @Override
    public Mono<Void> handle(ServerWebExchange exchange, Throwable ex) {
        if (exchange.getResponse().isCommitted()) {
            return Mono.error(ex);
        }

        HttpStatusCode status = HttpStatus.SERVICE_UNAVAILABLE;
        String message = "Dịch vụ xử lý đang bận hoặc tạm thời chưa sẵn sàng. Vui lòng thử lại sau ít giây.";

        if (ex instanceof ResponseStatusException rse) {
            status = rse.getStatusCode();
            message = switch (status.value()) {
                case 404 -> "Không tìm thấy đường dẫn chức năng yêu cầu.";
                case 405 -> "Phương thức gửi yêu cầu không được hỗ trợ tại đường dẫn này.";
                case 400 -> "Yêu cầu gửi lên không hợp lệ.";
                default -> status.value() >= 500
                        ? "Hệ thống đang gặp sự cố kết nối đến dịch vụ xử lý. Vui lòng thử lại sau."
                        : message;
            };
        }

        log.warn("Gateway error on {} {}: {} - {}",
                exchange.getRequest().getMethod(),
                exchange.getRequest().getURI().getPath(),
                status.value(),
                ex.getMessage());

        return GatewaySecurityConfig.writeJsonError(exchange, status, message);
    }
}
