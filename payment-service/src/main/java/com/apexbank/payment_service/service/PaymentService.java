package com.apexbank.payment_service.service;

import com.apexbank.payment_service.model.Transaction;
import com.apexbank.payment_service.repository.TransactionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.CreateQueueRequest;
import software.amazon.awssdk.services.sqs.model.SendMessageRequest;

import java.math.BigDecimal;
import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class PaymentService {

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);

    private final TransactionRepository repository;
    private final RestClient accountRestClient;
    private final boolean sqsEnabled;
    private SqsClient sqsClient;
    private String queueUrl;

    public PaymentService(
            TransactionRepository repository,
            @Value("${account.service.url}") String accountServiceUrl,
            @Value("${aws.sqs.enabled:false}") boolean sqsEnabled,
            @Value("${aws.region:ap-southeast-1}") String region,
            @Value("${aws.sqs.endpoint:}") String endpoint,
            @Value("${aws.sqs.queue-name:apexbank-notifications}") String queueName) {

        this.repository = repository;
        this.accountRestClient = RestClient.builder().baseUrl(accountServiceUrl).build();
        this.sqsEnabled = sqsEnabled;

        if (sqsEnabled) {
            var builder = SqsClient.builder().region(Region.of(region));
            if (endpoint != null && !endpoint.isBlank()) {
                builder.endpointOverride(URI.create(endpoint))
                       .credentialsProvider(StaticCredentialsProvider.create(
                           AwsBasicCredentials.create("test", "test")));
            }
            this.sqsClient = builder.build();
            this.queueUrl = this.sqsClient.createQueue(
                CreateQueueRequest.builder().queueName(queueName).build()
            ).queueUrl();
        }
    }

    public Transaction processPayment(String sender, String receiver, BigDecimal amount, String type) {
        // 1. Call account-service (Port 8081) to transfer balances
        try {
            Map<String, Object> transferBody = Map.of(
                "fromAccount", sender,
                "toAccount", receiver,
                "amount", amount
            );
            accountRestClient.post()
                    .uri("/api/v1/accounts/transfer")
                    .body(transferBody)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientResponseException ex) {
            throw new IllegalArgumentException("Account transfer failed: " + ex.getResponseBodyAsString());
        }

        // 2. Save transaction record
        String txId = "TX-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        Transaction tx = new Transaction(
            txId, sender, receiver, amount, type.toUpperCase(), "COMPLETED", Instant.now()
        );
        repository.save(tx);

        // 3. Publish event to AWS SQS
        String sqsPayload = String.format(
            "{\"txId\":\"%s\",\"from\":\"%s\",\"to\":\"%s\",\"amount\":%s,\"type\":\"%s\"}",
            txId, sender, receiver, amount, tx.getType()
        );

        if (sqsEnabled && sqsClient != null) {
            sqsClient.sendMessage(SendMessageRequest.builder()
                    .queueUrl(queueUrl)
                    .messageBody(sqsPayload)
                    .build());
            log.info("Sent event to AWS SQS: {}", sqsPayload);
        } else {
            log.info("[LOCAL SQS SIMULATION] Event ready for queue: {}", sqsPayload);
        }

        return tx;
    }

    public List<Transaction> getHistory(String accountNumber) {
        return repository.findBySenderAccount(accountNumber);
    }
}