package com.fastnotification.service;

import com.fastnotification.model.Note;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import io.github.resilience4j.bulkhead.annotation.Bulkhead;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import io.micrometer.core.annotation.Counted;
import io.micrometer.core.annotation.Timed;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

@Service
@RequiredArgsConstructor
@Slf4j
public class ExternalNotificationService {

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final AlertService alertService;
    private final MetricsService metricsService;

    @Value("${notification.delivery.topic:notification-delivery-events}")
    private String deliveryTopic;


    @CircuitBreaker(name = "external-service", fallbackMethod = "fallbackPushNotification")
    @Retry(name = "external-service-retry")
    @Bulkhead(name = "external-service-bulkhead")
    @RateLimiter(name = "api-rate-limiter")
    @Timed(value = "notification.push.duration", description = "Time taken for push notification")
    @Counted(value = "notification.push.attempts", description = "Number of push notification attempts")
    public CompletableFuture<Void> sendPushNotification(Note note) {
        return CompletableFuture.runAsync(() -> {
            try {
                log.info("Sending push notification event for note: {}", note.getId());
                
                // Send push delivery event to Kafka
                sendDeliveryEvent(note, "PUSH", "SENT");
                
                log.info("Successfully sent push notification event for note: {}", note.getId());
                metricsService.recordNotificationSuccess(1);
                
            } catch (Exception e) {
                log.error("Failed to send push notification event for note: {}", note.getId(), e);
                metricsService.recordNotificationError();
                throw new RuntimeException("Push notification failed", e);
            }
        });
    }


    // Fallback method for push notification
    public CompletableFuture<Void> fallbackPushNotification(Note note, Exception ex) {
        log.error("Push service circuit breaker opened for note: {}. No fallbacks available.", note.getId());
        
        metricsService.incrementCircuitBreakerOpenEvents();
        sendDeliveryEvent(note, "PUSH", "FAILED_CIRCUIT_BREAKER");
        
        alertService.sendCriticalAlert("Push Notification Service Failed", 
            String.format("Push notification service failed for note: %s. Manual intervention required.", note.getId()), 
            ex);
        
        return CompletableFuture.failedFuture(
            new RuntimeException("Push notification service failed - manual intervention required", ex));
    }

    private void sendDeliveryEvent(Note note, String channel, String status) {
        try {
            Map<String, Object> deliveryEvent = createDeliveryEvent(note, channel, status);
            String eventJson = objectMapper.writeValueAsString(deliveryEvent);
            String eventKey = note.getId() + "-" + channel + "-" + System.currentTimeMillis();
            
            kafkaTemplate.send(deliveryTopic, eventKey, eventJson)
                .thenRun(() -> log.debug("Delivery event sent to Kafka topic: {} for note: {}", deliveryTopic, note.getId()))
                .exceptionally(throwable -> {
                    log.error("Failed to send delivery event to Kafka topic: {} for note: {}", deliveryTopic, note.getId(), throwable);
                    return null;
                });
                
        } catch (Exception e) {
            log.error("Error serializing delivery event for Kafka", e);
            throw new RuntimeException("Failed to send delivery event to Kafka", e);
        }
    }
    
    private Map<String, Object> createDeliveryEvent(Note note, String channel, String status) {
        Map<String, Object> deliveryEvent = new HashMap<>();
        deliveryEvent.put("timestamp", LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME));
        deliveryEvent.put("noteId", note.getId());
        deliveryEvent.put("userId", note.getUserId());
        deliveryEvent.put("channel", channel);
        deliveryEvent.put("status", status);
        deliveryEvent.put("title", note.getTitle());
        deliveryEvent.put("content", note.getContent());
        deliveryEvent.put("reminderTime", note.getReminderTime().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME));
        
        return deliveryEvent;
    }
}