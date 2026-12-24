package com.nestmate.payment_service.service;

import com.nestmate.payment_service.dto.PaymentRequest;
import com.nestmate.payment_service.dto.PaymentResponse;
import com.nestmate.payment_service.entity.Payment;
import com.nestmate.payment_service.repository.PaymentRepository;
import com.stripe.Stripe;
import com.stripe.exception.StripeException;
import com.stripe.model.PaymentIntent;
import com.stripe.param.PaymentIntentCreateParams;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class PaymentService {

    private static final double VERIFICATION_FEE = 99.0;
    private static final String CURRENCY = "inr";

    @Autowired
    private PaymentRepository paymentRepository;

    @Value("${stripe.secret.key}")
    private String stripeSecretKey;

    public PaymentResponse createPaymentIntent(PaymentRequest request) throws StripeException {
        List<Payment> existing = paymentRepository.findByUserId(request.getUserId());
        for (Payment p : existing) {
            if (p.getStatus().equals("SUCCESS")) {
                throw new RuntimeException("User is already verified!");
            }
            if (p.getStatus().equals("PENDING")) {
                throw new RuntimeException("You already have a pending payment. Please complete it first.");
            }
        }

        //initialize Stripe with secret key
        Stripe.apiKey = stripeSecretKey;

        //create payment intent on Stripe
        PaymentIntentCreateParams params = PaymentIntentCreateParams.builder()
                .setAmount((long) (VERIFICATION_FEE * 100))
                .setCurrency(CURRENCY)
                .build();

        PaymentIntent intent = PaymentIntent.create(params);

        //save to DB
        Payment payment = new Payment();
        payment.setUserId(request.getUserId());
        payment.setCreatedAt(LocalDateTime.now());
        payment.setStripePaymentIntentId(intent.getId());
        payment.setCurrency(CURRENCY);
        payment.setAmount(VERIFICATION_FEE);
        payment.setStatus("PENDING");

        Payment saved = paymentRepository.save(payment);

        return mapToResponse(saved);
    }

    public void handleWebhook(String paymentIntentId) {
        paymentRepository.findByStripePaymentIntentId(paymentIntentId)
                .ifPresent(payment -> {
                    payment.setStatus("SUCCESS");
                    paymentRepository.save(payment);
                });
    }

    public List<PaymentResponse> getPaymentsByUser(Long userId) {
        return paymentRepository.findByUserId(userId)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    private PaymentResponse mapToResponse(Payment payment) {
        return new PaymentResponse(
                payment.getId(),
                payment.getUserId(),
                payment.getAmount(),
                payment.getCurrency(),
                payment.getStripePaymentIntentId(),
                payment.getStatus(),
                payment.getCreatedAt()
        );
    }
}

