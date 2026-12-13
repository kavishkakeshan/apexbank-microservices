package com.apexbank.loan_service.controller;

import com.apexbank.loan_service.model.LoanApplication;
import com.apexbank.loan_service.service.LoanService;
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
    public ResponseEntity<Object> applyLoan(@Valid @RequestBody LoanRequest req) {
        LoanApplication loan = loanService.applyForLoan(req.customerAccount(), req.amount());
        return ResponseEntity.status(HttpStatus.CREATED).body(loan);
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