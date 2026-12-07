package com.booking.payment.payment;

import com.booking.common.exception.BusinessException;
import com.booking.payment.domain.Invoice;
import com.booking.payment.domain.PaymentMethod;
import com.booking.payment.domain.PaymentStatus;
import com.booking.payment.domain.PaymentTransaction;
import com.booking.payment.messaging.PaymentKafkaTopics;
import com.booking.payment.repository.InvoiceRepository;
import com.booking.payment.repository.PaymentTransactionRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Điều phối thanh toán: chọn Strategy theo method + idempotency + xử lý callback.
 */
@Service
public class PaymentService {

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);

    private final Map<PaymentMethod, PaymentStrategy> strategies;
    private final PaymentTransactionRepository transactionRepository;
    private final InvoiceRepository invoiceRepository;
    private final IdempotencyService idempotencyService;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    public PaymentService(List<PaymentStrategy> strategies,
                          PaymentTransactionRepository transactionRepository,
                          InvoiceRepository invoiceRepository,
                          IdempotencyService idempotencyService,
                          KafkaTemplate<String, String> kafkaTemplate,
                          ObjectMapper objectMapper) {
        this.strategies = strategies.stream()
                .collect(Collectors.toMap(PaymentStrategy::method, Function.identity()));
        this.transactionRepository = transactionRepository;
        this.invoiceRepository = invoiceRepository;
        this.idempotencyService = idempotencyService;
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
    }

    public PaymentDtos.PayResponse pay(PaymentDtos.PayRequest request, String idempotencyKey) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw BusinessException.badRequest("Thiếu header 'Idempotency-Key' bắt buộc cho thanh toán");
        }
        PaymentStrategy strategy = strategies.get(request.method());
        if (strategy == null) {
            throw BusinessException.badRequest("Phương thức thanh toán không hỗ trợ: " + request.method());
        }

        // Fast path: cache idempotency
        Optional<PaymentDtos.PayResponse> cached = idempotencyService.findResult(idempotencyKey);
        if (cached.isPresent()) {
            return markReused(cached.get());
        }

        boolean locked = idempotencyService.acquireLock(idempotencyKey);
        try {
            // Đã tồn tại trong DB (kể cả khi Redis mất cache)
            Optional<PaymentTransaction> existing = transactionRepository.findByIdempotencyKey(idempotencyKey);
            if (existing.isPresent()) {
                PaymentDtos.PayResponse response = toResponse(existing.get(), true);
                idempotencyService.storeResult(idempotencyKey, response);
                return response;
            }

            PaymentTransaction transaction = new PaymentTransaction(request.bookingId(), request.orderId(),
                    request.amount(), request.method(), idempotencyKey);
            PaymentStrategy.PaymentInitResult init = strategy.createPayment(request, transaction.getId());
            transaction.setPayUrl(init.payUrl());
            transaction.setGatewayRef(init.gatewayRef());
            transactionRepository.save(transaction);

            PaymentDtos.PayResponse response = toResponse(transaction, false);
            idempotencyService.storeResult(idempotencyKey, response);
            return response;
        } finally {
            if (locked) {
                idempotencyService.releaseLock(idempotencyKey);
            }
        }
    }

    @Transactional
    public PaymentDtos.CallbackAck handleCallback(PaymentMethod method, Map<String, String> params) {
        PaymentStrategy strategy = strategies.get(method);
        if (strategy == null) {
            return new PaymentDtos.CallbackAck("99", "Phương thức không hỗ trợ");
        }
        PaymentStrategy.CallbackData data = strategy.parseCallback(params);
        if (!data.valid()) {
            log.warn("Callback {} có chữ ký không hợp lệ", method);
            return new PaymentDtos.CallbackAck("97", "Chữ ký không hợp lệ");
        }
        if (data.transactionId() == null) {
            return new PaymentDtos.CallbackAck("01", "Không xác định được giao dịch");
        }
        PaymentTransaction transaction = transactionRepository.findById(data.transactionId()).orElse(null);
        if (transaction == null) {
            return new PaymentDtos.CallbackAck("01", "Không tìm thấy giao dịch");
        }
        if (transaction.getStatus() == PaymentStatus.SUCCESS) {
            return new PaymentDtos.CallbackAck("00", "Giao dịch đã xác nhận trước đó");
        }

        transaction.setStatus(data.success() ? PaymentStatus.SUCCESS : PaymentStatus.FAILED);
        if (data.gatewayRef() != null && !data.gatewayRef().isBlank()) {
            transaction.setGatewayRef(data.gatewayRef());
        }
        transaction.setUpdatedAt(Instant.now());
        transactionRepository.save(transaction);

        if (data.success()) {
            invoiceRepository.findByTransactionId(transaction.getId())
                    .orElseGet(() -> invoiceRepository.save(new Invoice(
                            transaction.getId(), null, "[]", transaction.getAmount(), 0L, 0L)));
        }

        publishResult(transaction, data.message());
        return new PaymentDtos.CallbackAck("00", data.message());
    }

    public PaymentDtos.TransactionResponse getTransaction(java.util.UUID id) {
        PaymentTransaction transaction = transactionRepository.findById(id)
                .orElseThrow(() -> BusinessException.notFound("Không tìm thấy giao dịch " + id));
        return new PaymentDtos.TransactionResponse(transaction.getId(), transaction.getMethod(),
                transaction.getStatus(), transaction.getAmount(), transaction.getGatewayRef(), transaction.getPayUrl());
    }

    private void publishResult(PaymentTransaction transaction, String message) {
        String topic = transaction.getStatus() == PaymentStatus.SUCCESS
                ? PaymentKafkaTopics.PAYMENT_SUCCESS : PaymentKafkaTopics.PAYMENT_FAILED;
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("transactionId", transaction.getId());
        payload.put("bookingId", transaction.getBookingId());
        payload.put("orderId", transaction.getOrderId());
        payload.put("amount", transaction.getAmount());
        payload.put("method", transaction.getMethod());
        payload.put("gatewayRef", transaction.getGatewayRef());
        payload.put("status", transaction.getStatus());
        payload.put("message", message);
        try {
            kafkaTemplate.send(topic, transaction.getId().toString(),
                    objectMapper.writeValueAsString(payload));
        } catch (Exception e) {
            log.warn("Không gửi được event {}: {}", topic, e.getMessage());
        }
    }

    private PaymentDtos.PayResponse toResponse(PaymentTransaction transaction, boolean reused) {
        return new PaymentDtos.PayResponse(transaction.getId(), transaction.getMethod(), transaction.getStatus(),
                transaction.getAmount(), transaction.getPayUrl(), transaction.getGatewayRef(), reused);
    }

    private PaymentDtos.PayResponse markReused(PaymentDtos.PayResponse response) {
        return new PaymentDtos.PayResponse(response.transactionId(), response.method(), response.status(),
                response.amount(), response.payUrl(), response.gatewayRef(), true);
    }
}
