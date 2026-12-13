package com.apexbank.notification_service.controller;

import com.apexbank.notification_service.service.SqsNotificationListener;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationController {

    private final SqsNotificationListener listener;

    public NotificationController(SqsNotificationListener listener) {
        this.listener = listener;
    }

    @GetMapping
    public Map<String, Object> getStatus() {
        var logs = listener.getSentNotifications();
        return Map.of(
            "service", "notification-service",
            "status", "UP",
            "dispatchedCount", logs.size(),
            "notifications", logs
        );
    }
}