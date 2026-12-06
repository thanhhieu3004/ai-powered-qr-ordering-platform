package com.booking.gateway.fallback;

import com.booking.gateway.dto.GatewayErrorResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

/**
 * Fallback khi Circuit Breaker mở hoặc service đích không khả dụng.
 *
 * <p>Các route trỏ fallback về {@code /fallback/{service}}; controller trả về HTTP 503
 * với envelope lỗi thống nhất để client hiển thị thông báo thân thiện.</p>
 */
@RestController
public class FallbackController {

    @RequestMapping(value = "/fallback/{service}", produces = MediaType.APPLICATION_JSON_VALUE)
    public Mono<ResponseEntity<GatewayErrorResponse>> fallback(@PathVariable String service) {
        GatewayErrorResponse body = GatewayErrorResponse.of(
                "SERVICE_UNAVAILABLE",
                "Dịch vụ '%s' đang tạm thời không khả dụng. Vui lòng thử lại sau ít giây."
                        .formatted(service));
        return Mono.just(ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(body));
    }
}
