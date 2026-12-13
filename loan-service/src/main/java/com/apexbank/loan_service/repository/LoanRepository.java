package com.apexbank.loan_service.repository;

import com.apexbank.loan_service.model.LoanApplication;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface LoanRepository extends JpaRepository<LoanApplication, String> {
    List<LoanApplication> findByCustomerAccount(String customerAccount);
}