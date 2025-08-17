package com.fastnotification.service;

import com.fastnotification.model.Note;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.annotation.Counted;
import io.micrometer.core.annotation.Timed;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Service;

import java.util.concurrent.CompletableFuture;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationProducer {

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final MetricsService metricsService;

    @Value("${notification.kafka.topic:notification-events}")
    private String notificationTopic;

    @Timed(value = "notification.producer.send.time", description = "Time taken to send notification to Kafka")
    @Counted(value = "notification.producer.attempts", description = "Number of attempts to send notification to Kafka")
    public CompletableFuture<Void> sendNotificationEvent(Note note) {
        try {
            String noteJson = objectMapper.writeValueAsString(note);
            
            // Use note ID as partition key for better distribution
            String partitionKey = note.getId();
            
            metricsService.incrementKafkaProducerAttempts();
            
            CompletableFuture<SendResult<String, String>> future = 
                kafkaTemplate.send(notificationTopic, partitionKey, noteJson);
            
            return future.handle((result, throwable) -> {
                if (throwable != null) {
                    log.error("Failed to send notification event for note: {}", note.getId(), throwable);
                    metricsService.incrementKafkaProducerErrors();
                    throw new RuntimeException("Failed to send notification event", throwable);
                } else {
                    log.debug("Successfully sent notification event for note: {} to topic: {} partition: {}", 
                        note.getId(), result.getRecordMetadata().topic(), result.getRecordMetadata().partition());
                    metricsService.incrementKafkaProducerSuccess();
                    return null;
                }
            });
            
        } catch (Exception e) {
            log.error("Error serializing note for Kafka: {}", note.getId(), e);
            metricsService.incrementKafkaProducerErrors();
            return CompletableFuture.failedFuture(e);
        }
    }

    @Timed(value = "notification.producer.bulk.send.time", description = "Time taken to send bulk notifications to Kafka")
    public CompletableFuture<Void> sendBulkNotificationEvents(java.util.List<Note> notes) {
        if (notes == null || notes.isEmpty()) {
            return CompletableFuture.completedFuture(null);
        }

        log.info("Sending {} notification events to Kafka", notes.size());
        
        CompletableFuture<Void>[] futures = notes.stream()
            .map(this::sendNotificationEvent)
            .toArray(CompletableFuture[]::new);

        return CompletableFuture.allOf(futures)
            .thenRun(() -> {
                log.info("Successfully sent {} notification events to Kafka", notes.size());
                metricsService.recordKafkaBulkSend(notes.size());
            })
            .exceptionally(throwable -> {
                log.error("Failed to send bulk notification events", throwable);
                metricsService.incrementKafkaProducerErrors();
                throw new RuntimeException("Failed to send bulk notification events", throwable);
            });
    }
}