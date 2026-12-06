package com.booking.payment.web;

import com.booking.common.dto.ApiResponse;
import com.booking.payment.domain.PaymentMethod;
import com.booking.payment.payment.PaymentDtos;
import com.booking.payment.payment.PaymentService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/payment")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping("/pay")
    public ApiResponse<PaymentDtos.PayResponse> pay(@RequestHeader("Idempotency-Key") String idempotencyKey,
                                                    @Valid @RequestBody PaymentDtos.PayRequest request) {
        return ApiResponse.ok(paymentService.pay(request, idempotencyKey));
    }

    @GetMapping("/vnpay/return")
    public ApiResponse<PaymentDtos.CallbackAck> vnpayReturn(HttpServletRequest request) {
        return ApiResponse.ok(paymentService.handleCallback(PaymentMethod.VNPAY, toMap(request.getParameterMap())));
    }

    @GetMapping("/vnpay/ipn")
    public ApiResponse<PaymentDtos.CallbackAck> vnpayIpn(HttpServletRequest request) {
        return ApiResponse.ok(paymentService.handleCallback(PaymentMethod.VNPAY, toMap(request.getParameterMap())));
    }

    @GetMapping("/momo/return")
    public ApiResponse<PaymentDtos.CallbackAck> momoReturn(@RequestParam Map<String, String> params) {
        return ApiResponse.ok(paymentService.handleCallback(PaymentMethod.MOMO, params));
    }

    @PostMapping("/momo/ipn")
    public ApiResponse<PaymentDtos.CallbackAck> momoIpn(@RequestBody Map<String, Object> body) {
        Map<String, String> params = new LinkedHashMap<>();
        body.forEach((key, value) -> params.put(key, value == null ? "" : String.valueOf(value)));
        return ApiResponse.ok(paymentService.handleCallback(PaymentMethod.MOMO, params));
    }

    @GetMapping("/transactions/{id}")
    public ApiResponse<PaymentDtos.TransactionResponse> transaction(@PathVariable UUID id) {
        return ApiResponse.ok(paymentService.getTransaction(id));
    }

    private Map<String, String> toMap(Map<String, String[]> parameterMap) {
        Map<String, String> params = new LinkedHashMap<>();
        parameterMap.forEach((key, values) -> params.put(key, values.length > 0 ? values[0] : ""));
        return params;
    }
}
