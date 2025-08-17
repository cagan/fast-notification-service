package com.fastnotification.service;

import com.fastnotification.model.Note;
import com.fastnotification.repository.NoteRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import io.micrometer.core.annotation.Counted;
import io.micrometer.core.annotation.Timed;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.concurrent.CompletableFuture;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationConsumer {

    private final ObjectMapper objectMapper;
    private final NotificationRetryService notificationRetryService;
    private final NoteRepository noteRepository;
    private final AlertService alertService;
    private final MetricsService metricsService;

    // OLD CONSUMER COMPLETELY DISABLED - USING HighThroughputNotificationConsumer
    /*
    @KafkaListener(
        topics = "${notification.kafka.topic:notification-events}",
        groupId = "${notification.kafka.consumer.group-id:notification-consumer-group}",
        concurrency = "${notification.kafka.consumer.concurrency:10}"
    )
    @Timed(value = "notification.consumer.processing.time", description = "Time taken to process notification from Kafka")
    @Counted(value = "notification.consumer.attempts", description = "Number of attempts to process notification from Kafka")
    @CircuitBreaker(name = "notification-processing", fallbackMethod = "fallbackProcessNotification")
    @Retry(name = "notification-processing")
    public void processNotification_DISABLED(
            @Payload String noteJson,
            @Header(KafkaHeaders.RECEIVED_TOPIC) String topic,
            @Header(KafkaHeaders.RECEIVED_PARTITION) int partition,
            @Header(KafkaHeaders.OFFSET) long offset,
            Acknowledgment acknowledgment) {

        log.debug("Processing notification from topic: {}, partition: {}, offset: {}", topic, partition, offset);
        
        try {
            metricsService.incrementKafkaConsumerAttempts();
            
            // Deserialize the note
            Note note = objectMapper.readValue(noteJson, Note.class);
            
            // Process the notification asynchronously
            processNotificationInternal(note);
            
            // Acknowledge the message only after successful processing
            acknowledgment.acknowledge();
            
            metricsService.incrementKafkaConsumerSuccess();
            log.debug("Successfully processed notification for note: {}", note.getId());
            
        } catch (Exception e) {
            log.error("Error processing notification from Kafka. Topic: {}, Partition: {}, Offset: {}", 
                topic, partition, offset, e);
            
            metricsService.incrementKafkaConsumerErrors();
            
            // Send alert for processing failure
            alertService.sendAlert("Kafka Consumer Error", 
                String.format("Failed to process notification from topic: %s, partition: %d, offset: %d. Error: %s", 
                    topic, partition, offset, e.getMessage()), 
                AlertService.AlertType.ERROR);
            
            // Don't acknowledge - let Kafka retry or send to DLQ
            throw new RuntimeException("Failed to process notification", e);
        }
    }

    private CompletableFuture<Void> processNotificationInternal(Note note) {
        return CompletableFuture.runAsync(() -> {
            try {
                // Record notification start
                metricsService.recordNotificationStart();
                
                // Send notification with retry and circuit breaker (async)
                notificationRetryService.sendNotificationWithRetry(note);
                
                // Mark as processed immediately (fire and forget approach)
                note.setNotified(true);
                note.setProcessing(false);
                note.setNotifiedAt(LocalDateTime.now());
                noteRepository.save(note);
                
                // Record success
                metricsService.recordNotificationSuccess(1);
                
            } catch (Exception e) {
                log.error("Error sending notification for note: {}", note.getId(), e);
                
                // Mark as failed
                note.setProcessing(false);
                noteRepository.save(note);
                
                // Record failure
                metricsService.recordNotificationError();
                
                // Send alert for notification failure
                alertService.sendAlert("Notification Failed", 
                    "Failed to send notification for note: " + note.getId(), 
                    AlertService.AlertType.ERROR);
                
                throw new RuntimeException("Failed to send notification", e);
            }
        });
    }

    public void fallbackProcessNotification(
            String noteJson,
            String topic,
            int partition,
            long offset,
            Acknowledgment acknowledgment,
            Exception ex) {
        
        log.error("Circuit breaker opened for notification processing. Topic: {}, Partition: {}, Offset: {}", 
            topic, partition, offset, ex);
        
        metricsService.incrementCircuitBreakerOpenEvents();
        
        // Send critical alert when circuit breaker opens
        alertService.sendCriticalAlert(
            "Notification Processing Circuit Breaker Open",
            String.format("Circuit breaker opened for notification processing. Topic: %s, Partition: %d, Offset: %d", 
                topic, partition, offset),
            ex
        );
        
        // Don't acknowledge - let the message be retried later or sent to DLQ
        throw new RuntimeException("Circuit breaker open for notification processing", ex);
    }

    @KafkaListener(
        topics = "${notification.kafka.dlq.topic:notification-events-dlq}",
        groupId = "${notification.kafka.consumer.dlq-group-id:notification-dlq-consumer-group}"
    )
    @Timed(value = "notification.dlq.processing.time", description = "Time taken to process notification from DLQ")
    public void processDLQNotification(
            @Payload String noteJson,
            @Header(KafkaHeaders.RECEIVED_TOPIC) String topic,
            @Header(KafkaHeaders.RECEIVED_PARTITION) int partition,
            @Header(KafkaHeaders.OFFSET) long offset,
            Acknowledgment acknowledgment) {

        log.warn("Processing notification from DLQ. Topic: {}, Partition: {}, Offset: {}", topic, partition, offset);
        
        try {
            metricsService.incrementDLQProcessingAttempts();
            
            Note note = objectMapper.readValue(noteJson, Note.class);
            
            // Send critical alert for DLQ processing
            alertService.sendCriticalAlert(
                "Notification in Dead Letter Queue",
                String.format("Processing notification from DLQ for note: %s", note.getId()),
                null
            );
            
            // Mark note as failed in database
            note.setProcessing(false);
            note.setNotified(false);
            noteRepository.save(note);
            
            acknowledgment.acknowledge();
            metricsService.incrementDLQProcessingSuccess();
            
        } catch (Exception e) {
            log.error("Error processing notification from DLQ. Topic: {}, Partition: {}, Offset: {}", 
                topic, partition, offset, e);
            
            metricsService.incrementDLQProcessingErrors();
            acknowledgment.acknowledge(); // Acknowledge to prevent infinite loop
        }
    }
    */
}