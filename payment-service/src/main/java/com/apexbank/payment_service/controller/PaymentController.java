package com.apexbank.payment_service.controller;

import com.apexbank.payment_service.model.Transaction;
import com.apexbank.payment_service.service.PaymentService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/payments")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    public record PaymentRequest(
        @NotBlank String senderAccount,
        @NotBlank String receiverAccount,
        @NotNull @DecimalMin("1.00") BigDecimal amount,
        @NotBlank String type
    ) {}

    @PostMapping
    public ResponseEntity<Object> createPayment(@Valid @RequestBody PaymentRequest req) {
        Transaction tx = paymentService.processPayment(
            req.senderAccount(), req.receiverAccount(), req.amount(), req.type()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(tx);
    }

    @GetMapping("/history/{accountNumber}")
    public List<Transaction> getHistory(@PathVariable String accountNumber) {
        return paymentService.getHistory(accountNumber);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Object> handleBadRequest(IllegalArgumentException ex) {
        return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
    }
}