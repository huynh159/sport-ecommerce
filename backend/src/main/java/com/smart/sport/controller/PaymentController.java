package com.smart.sport.controller;

import com.smart.sport.security.AuthUser;
import com.smart.sport.service.PaymentService;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/payment")
public class PaymentController {

    private final PaymentService payments;

    public PaymentController(PaymentService payments) {
        this.payments = payments;
    }

    @PostMapping("/vnpay/create-payment")
    Map<String, String> create(@AuthenticationPrincipal AuthUser me, @RequestParam Integer orderId,
                               HttpServletRequest request) {
        return Map.of("paymentUrl", payments.createPaymentUrl(orderId, me.userId(), request.getRemoteAddr()));
    }

    /** Dia chi khai bao trong trang quan tri VNPay (IPN URL). */
    @GetMapping("/vnpay-ipn")
    Map<String, String> ipn(@RequestParam Map<String, String> params) {
        PaymentService.Result result = payments.process(params);
        return Map.of("RspCode", result.code, "Message", result.message);
    }

    @GetMapping("/vnpay-callback")
    ResponseEntity<Void> callback(@RequestParam Map<String, String> params) {
        return ResponseEntity.status(HttpStatus.FOUND).location(URI.create(payments.handleCallback(params))).build();
    }
}
