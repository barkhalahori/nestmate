package com.nestmate.payment_service.controller;

import com.nestmate.payment_service.dto.PaymentRequest;
import com.nestmate.payment_service.dto.PaymentResponse;
import com.nestmate.payment_service.service.PaymentService;
import com.stripe.exception.StripeException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.List;

@RestController
@RequestMapping("/payments")
public class PaymentController {
    @Autowired
    private PaymentService paymentService;

    @PostMapping("/webhook")
    public void handleWebhook(@RequestBody String paymentIntentId){
        paymentService.handleWebhook(paymentIntentId);
    }

    @PostMapping("/create-intent")
    public PaymentResponse createPaymentIntent(@RequestBody PaymentRequest request,
                                               @RequestAttribute("userId") Long tokenUserId) throws StripeException {
        // The payer is whoever the verified token says, never what the client claims
        request.setUserId(tokenUserId);
        return paymentService.createPaymentIntent(request);
    }

    @GetMapping("/{userId}")
    public ResponseEntity<List<PaymentResponse>> getPaymentsByUser(@PathVariable Long userId,
                                                                   @RequestAttribute("userId") Long tokenUserId){
        // You may only see your own payments
        if (!userId.equals(tokenUserId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        return ResponseEntity.ok(paymentService.getPaymentsByUser(userId));
    }
}