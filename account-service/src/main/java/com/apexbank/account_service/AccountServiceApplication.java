package com.apexbank.account_service;

import com.apexbank.account_service.model.Account;
import com.apexbank.account_service.repository.AccountRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

import java.math.BigDecimal;

@SpringBootApplication
public class AccountServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(AccountServiceApplication.class, args);
    }

    @Bean
    CommandLineRunner loadSampleAccounts(AccountRepository repo) {
        return args -> {
            if (repo.count() == 0) {
                repo.save(new Account("ACC-1001", "Kasun Perera", new BigDecimal("100000.00")));
                repo.save(new Account("ACC-2002", "Nimali Silva", new BigDecimal("50000.00")));
                repo.save(new Account("APEX-LOAN-POOL", "ApexBank Loan Fund", new BigDecimal("10000000.00")));
            }
        };
    }
}