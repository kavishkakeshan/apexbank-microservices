package com.apexbank.payment_service.repository;

import com.apexbank.payment_service.model.Transaction;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface TransactionRepository extends JpaRepository<Transaction, String> {
    List<Transaction> findBySenderAccount(String senderAccount);
}