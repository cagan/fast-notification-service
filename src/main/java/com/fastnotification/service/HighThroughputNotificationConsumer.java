package com.fastnotification.service;

import com.fastnotification.model.Note;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.CompletableFuture;

@Service
@RequiredArgsConstructor
@Slf4j
public class HighThroughputNotificationConsumer {

    private final ObjectMapper objectMapper;
    private final BatchNotificationProcessor batchProcessor;
    private final MetricsService metricsService;

    @KafkaListener(
        topics = "${notification.kafka.topic:notification-events}",
        groupId = "${notification.kafka.consumer.group-id:notification-consumer-group}",
        concurrency = "${notification.kafka.consumer.concurrency:50}",
        containerFactory = "batchKafkaListenerFactory"
    )
    @Async("notificationTaskExecutor")
    public CompletableFuture<Void> processBatchNotifications(
            @Payload List<String> noteJsonList,
            @Header(KafkaHeaders.RECEIVED_TOPIC) String topic,
            @Header(KafkaHeaders.RECEIVED_PARTITION) List<Integer> partitions,
            @Header(KafkaHeaders.OFFSET) List<Long> offsets,
            Acknowledgment acknowledgment) {

        return CompletableFuture.runAsync(() -> {
            try {
                log.debug("Processing batch of {} notifications from topic: {}", noteJsonList.size(), topic);
                
                // Deserialize all notes
                List<Note> notes = noteJsonList.stream()
                    .map(this::deserializeNote)
                    .filter(note -> note != null)
                    .toList();
                
                if (!notes.isEmpty()) {
                    // Process batch asynchronously
                    batchProcessor.processBatch(notes);
                    
                    // Acknowledge all messages
                    acknowledgment.acknowledge();
                    
                    metricsService.incrementKafkaConsumerSuccess(notes.size());
                    log.debug("Successfully processed batch of {} notifications", notes.size());
                } else {
                    acknowledgment.acknowledge();
                }
                
            } catch (Exception e) {
                log.error("Error processing notification batch from topic: {}", topic, e);
                metricsService.incrementKafkaConsumerErrors();
                throw new RuntimeException("Failed to process notification batch", e);
            }
        });
    }
    
    private Note deserializeNote(String noteJson) {
        try {
            return objectMapper.readValue(noteJson, Note.class);
        } catch (Exception e) {
            log.error("Failed to deserialize note: {}", noteJson, e);
            return null;
        }
    }
}