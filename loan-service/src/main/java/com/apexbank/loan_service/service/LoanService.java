package com.apexbank.loan_service.service;

import com.apexbank.loan_service.model.LoanApplication;
import com.apexbank.loan_service.repository.LoanRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class LoanService {

    private final LoanRepository repository;
    private final RestClient accountClient;
    private final RestClient paymentClient;

    public record PaymentResult(String transactionId, String status) {}

    public LoanService(
            LoanRepository repository,
            @Value("${services.account-url}") String accountUrl,
            @Value("${services.payment-url}") String paymentUrl) {
        this.repository = repository;
        this.accountClient = RestClient.builder().baseUrl(accountUrl).build();
        this.paymentClient = RestClient.builder().baseUrl(paymentUrl).build();
    }

    public LoanApplication applyForLoan(String customerAccount, BigDecimal amount) {
        String loanId = "LN-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        // 1. Validate micro-loan limit (Max 100,000)
        if (amount.compareTo(new BigDecimal("100000.00")) > 0) {
            LoanApplication rejected = new LoanApplication(
                loanId, customerAccount, amount, "REJECTED_LIMIT_EXCEEDED", null, Instant.now()
            );
            repository.save(rejected);
            throw new IllegalArgumentException("Instant micro-loan limit is 100,000.00");
        }

        // 2. Verify customer account exists in account-service (Port 8081)
        try {
            accountClient.get()
                    .uri("/api/v1/accounts/{acc}", customerAccount)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientResponseException ex) {
            throw new IllegalArgumentException("Invalid customer account: " + customerAccount);
        }

        // 3. Disburse loan via payment-service (Port 8082) -> also triggers SQS event
        PaymentResult paymentResult;
        try {
            Map<String, Object> paymentPayload = Map.of(
                "senderAccount", "APEX-LOAN-POOL",
                "receiverAccount", customerAccount,
                "amount", amount,
                "type", "MICRO_LOAN"
            );

            paymentResult = paymentClient.post()
                    .uri("/api/v1/payments")
                    .body(paymentPayload)
                    .retrieve()
                    .body(PaymentResult.class);
        } catch (RestClientResponseException ex) {
            throw new IllegalArgumentException("Loan disbursement failed: " + ex.getResponseBodyAsString());
        }

        String txId = (paymentResult != null) ? paymentResult.transactionId() : "UNKNOWN";

        // 4. Save approved loan record
        LoanApplication approved = new LoanApplication(
            loanId, customerAccount, amount, "APPROVED_AND_DISBURSED", txId, Instant.now()
        );
        return repository.save(approved);
    }

    public List<LoanApplication> getLoansByAccount(String customerAccount) {
        return repository.findByCustomerAccount(customerAccount);
    }
}