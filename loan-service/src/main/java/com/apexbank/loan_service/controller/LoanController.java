package com.apexbank.loan_service.controller;

import com.apexbank.loan_service.model.LoanApplication;
import com.apexbank.loan_service.service.LoanService;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/loans")
public class LoanController {

    private final LoanService loanService;

    public LoanController(LoanService loanService) {
        this.loanService = loanService;
    }

    public record LoanRequest(
        @NotBlank String customerAccount,
        @NotNull @DecimalMin("500.00") BigDecimal amount
    ) {}

    @PostMapping("/apply")
    @CircuitBreaker(name = "paymentService", fallbackMethod = "paymentFallback")
    public ResponseEntity<Object> applyLoan(@Valid @RequestBody LoanRequest request) {
        LoanApplication loan = loanService.applyForLoan(request.customerAccount(), request.amount());
        return ResponseEntity.status(HttpStatus.CREATED).body(loan);
    }

    public ResponseEntity<Object> paymentFallback(LoanRequest request, Throwable t) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of(
                "timestamp", LocalDateTime.now().toString(),
                "status", 503,
                "error", "Service Unavailable",
                "message", "Payment Service Temporarily Unavailable. Please try again later.",
                "fallbackTriggered", true
        ));
    }

    @GetMapping("/account/{customerAccount}")
    public List<LoanApplication> getCustomerLoans(@PathVariable String customerAccount) {
        return loanService.getLoansByAccount(customerAccount);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Object> handleBadRequest(IllegalArgumentException ex) {
        return ResponseEntity.badRequest().body(Map.of("error", ex.getMessage()));
    }
}