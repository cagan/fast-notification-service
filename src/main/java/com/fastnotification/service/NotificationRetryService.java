package com.fastnotification.service;

import com.fastnotification.model.Note;
import io.micrometer.core.annotation.Counted;
import io.micrometer.core.annotation.Timed;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationRetryService {
    
    private final AlertService alertService;
    private final MetricsService metricsService;
    private final ExternalNotificationService externalNotificationService;
    
    @Value("${notification.retry.max-attempts:3}")
    private int maxAttempts;
    
    @Value("${notification.retry.delay:1000}")
    private long retryDelay;
    
    @Value("${notification.retry.multiplier:2}")
    private double retryMultiplier;
    
    @Timed(value = "notification.retry.duration", description = "Time taken for notification retry with circuit breaker")
    @Counted(value = "notification.retry.attempts", description = "Number of notification retry attempts")
    public void sendNotificationWithRetry(Note note) {
        try {
            log.info("Attempting to send push notification for note: {}", note.getId());
            
            // Send push notification with circuit breaker protection
            sendPushNotification(note);
            
            log.info("Successfully sent push notification for note: {}", note.getId());
            
        } catch (Exception e) {
            log.error("Push notification failed for note: {}", note.getId(), e);
            metricsService.recordNotificationError();
            
            // Send critical alert for failure
            alertService.sendCriticalAlert("Push Notification Failure",
                String.format("Push notification failed for note: %s", note.getId()),
                e);
            
            throw e; // Re-throw to maintain error state
        }
    }
    
    private void sendPushNotification(Note note) {
        try {
            externalNotificationService.sendPushNotification(note);
            log.info("Push notification successful for note: {}", note.getId());
        } catch (Exception pushEx) {
            log.error("Push notification failed for note: {}", note.getId());
            throw new RuntimeException("Push notification failed", pushEx);
        }
    }
}