package com.nestmate.payment_service.controller;

import com.nestmate.payment_service.dto.PaymentRequest;
import com.nestmate.payment_service.dto.PaymentResponse;
import com.nestmate.payment_service.service.PaymentService;
import com.stripe.exception.StripeException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import com.stripe.model.PaymentIntent;
import com.stripe.exception.SignatureVerificationException;
import com.stripe.model.Event;
import com.stripe.net.Webhook;
import org.springframework.beans.factory.annotation.Value;

import java.util.List;

@RestController
@RequestMapping("/payments")
public class PaymentController {
    @Value("${stripe.webhook.secret}")
    private String webhookSecret;

    @Autowired
    private PaymentService paymentService;

    @PostMapping("/webhook")
    public ResponseEntity<String> handleWebhook(
            @RequestBody String payload,
            @RequestHeader(value = "Stripe-Signature", required = false) String sigHeader) {

        if (sigHeader == null) {
            return ResponseEntity.badRequest().body("Missing Stripe-Signature header");
        }

        Event event;
        try {
            // Recomputes the signature with our secret, compares it, and rejects old timestamps
            event = Webhook.constructEvent(payload, sigHeader, webhookSecret);
        } catch (SignatureVerificationException e) {
            return ResponseEntity.badRequest().body("Invalid signature");
        }

        if ("payment_intent.succeeded".equals(event.getType())) {
            try {
                // Only reached after the signature has been verified
                PaymentIntent intent = (PaymentIntent) event.getDataObjectDeserializer().deserializeUnsafe();
                paymentService.handleWebhook(intent.getId());
            } catch (Exception e) {
                return ResponseEntity.badRequest().body("Unreadable event data");
            }
        }
        return ResponseEntity.ok("ok");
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