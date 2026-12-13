package com.apexbank.notification_service.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.CreateQueueRequest;
import software.amazon.awssdk.services.sqs.model.DeleteMessageRequest;
import software.amazon.awssdk.services.sqs.model.Message;
import software.amazon.awssdk.services.sqs.model.ReceiveMessageRequest;

import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

@Service
public class SqsNotificationListener {

    private static final Logger log = LoggerFactory.getLogger(SqsNotificationListener.class);

    public record NotificationLog(String messageId, String payload, String sentAt) {}

    private final boolean sqsEnabled;
    private SqsClient sqsClient;
    private String queueUrl;
    private final List<NotificationLog> sentNotifications = new CopyOnWriteArrayList<>();

    public SqsNotificationListener(
            @Value("${aws.sqs.enabled:false}") boolean sqsEnabled,
            @Value("${aws.region:ap-southeast-1}") String region,
            @Value("${aws.sqs.endpoint:}") String endpoint,
            @Value("${aws.sqs.queue-name:apexbank-notifications}") String queueName) {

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
            log.info("Connected to AWS SQS Queue: {}", this.queueUrl);
        } else {
            log.info("Notification Service running in Local Mode");
        }
    }

    @Scheduled(fixedDelay = 3000)
    public void pollSqsMessages() {
        if (!sqsEnabled || sqsClient == null) {
            return;
        }

        List<Message> messages = sqsClient.receiveMessage(ReceiveMessageRequest.builder()
                .queueUrl(queueUrl)
                .maxNumberOfMessages(5)
                .waitTimeSeconds(1)
                .build()).messages();

        for (Message msg : messages) {
            log.info("[SMS & EMAIL DISPATCHED] AWS SQS Event -> {}", msg.body());

            sentNotifications.add(new NotificationLog(
                msg.messageId(),
                msg.body(),
                Instant.now().toString()
            ));

            sqsClient.deleteMessage(DeleteMessageRequest.builder()
                    .queueUrl(queueUrl)
                    .receiptHandle(msg.receiptHandle())
                    .build());
        }
    }

    public List<NotificationLog> getSentNotifications() {
        return sentNotifications;
    }
}