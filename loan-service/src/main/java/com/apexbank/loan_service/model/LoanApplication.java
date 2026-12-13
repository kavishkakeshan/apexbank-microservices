package com.apexbank.loan_service.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "loan_applications")
public class LoanApplication {

    @Id
    private String loanId;

    @Column(nullable = false)
    private String customerAccount;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false)
    private String status;

    private String paymentTransactionId;

    @Column(nullable = false)
    private Instant appliedAt;

    public LoanApplication() {}

    public LoanApplication(String loanId, String customerAccount, BigDecimal amount,
                           String status, String paymentTransactionId, Instant appliedAt) {
        this.loanId = loanId;
        this.customerAccount = customerAccount;
        this.amount = amount;
        this.status = status;
        this.paymentTransactionId = paymentTransactionId;
        this.appliedAt = appliedAt;
    }

    public String getLoanId() { return loanId; }
    public String getCustomerAccount() { return customerAccount; }
    public BigDecimal getAmount() { return amount; }
    public String getStatus() { return status; }
    public String getPaymentTransactionId() { return paymentTransactionId; }
    public Instant getAppliedAt() { return appliedAt; }
}