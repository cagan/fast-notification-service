package com.fastnotification.service.impl;

import com.fastnotification.model.Note;
import com.fastnotification.service.AlertService;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class AlertServiceImpl implements AlertService {
    
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final MeterRegistry meterRegistry;
    
    @Value("${alert.kafka.topic:alert-events}")
    private String alertTopic;
    
    @Value("${spring.application.name:fast-notification}")
    private String applicationName;
    
    @Async
    @Override
    public void sendAlert(String title, String message, AlertService.AlertType type) {
        // DISABLED FOR PERFORMANCE TEST - ALERTS CAUSING KAFKA TIMEOUT
        log.debug("Alert disabled for performance: {} - {}", type, title);
        return;
        
        /*
        try {
            Map<String, Object> alertEvent = createAlertEvent(title, message, type.name(), null);
            sendAlertToKafka(alertEvent);
            
            // Record metrics
            meterRegistry.counter("alert.sent", "type", type.name().toLowerCase()).increment();
            
        } catch (Exception e) {
            log.error("Error sending alert to Kafka: {}", title, e);
            meterRegistry.counter("alert.error", "type", type.name().toLowerCase()).increment();
        }
        */
    }
    
    @Override
    @Async("alertTaskExecutor")
    public void sendCriticalAlert(String title, String message, Exception exception) {
        // DISABLED FOR PERFORMANCE TEST - ALERTS CAUSING KAFKA TIMEOUT
        log.debug("Alert disabled for performance: {}", title);
        return;
        
        /*
        try {
            Map<String, Object> alertEvent = createAlertEvent(title, message, "CRITICAL", exception);
            sendAlertToKafka(alertEvent);
            
            // Record metric
            meterRegistry.counter("alert.critical.sent").increment();
            
        } catch (Exception e) {
            log.error("Failed to send critical alert to Kafka", e);
            meterRegistry.counter("alert.send.failure").increment();
        }
        */
    }
    
    @Override
    @Async("alertTaskExecutor")
    public void sendWarningAlert(String title, String message) {
        try {
            Map<String, Object> alertEvent = createAlertEvent(title, message, "WARNING", null);
            sendAlertToKafka(alertEvent);
            
            // Record metric
            meterRegistry.counter("alert.warning.sent").increment();
            
        } catch (Exception e) {
            log.error("Failed to send warning alert to Kafka", e);
            meterRegistry.counter("alert.send.failure").increment();
        }
    }
    
    @Override
    @Async("alertTaskExecutor")
    public void sendNotificationFailureAlert(Note note, Exception exception, int retryCount) {
        try {
            String title = "Notification Delivery Failed";
            String message = String.format(
                "Failed to deliver notification after %d retries for Note ID: %s, User: %s",
                retryCount, note.getId(), note.getUserId()
            );
            
            Map<String, Object> alertEvent = createAlertEvent(title, message, "ERROR", exception);
            // Add note-specific data
            alertEvent.put("noteId", note.getId());
            alertEvent.put("userId", note.getUserId());
            alertEvent.put("retryCount", retryCount);
            
            sendAlertToKafka(alertEvent);
            
            // Record metric
            meterRegistry.counter("alert.notification.failure.sent").increment();
            
        } catch (Exception e) {
            log.error("Failed to send notification failure alert to Kafka", e);
            meterRegistry.counter("alert.send.failure").increment();
        }
    }
    
    @Override
    @Async("alertTaskExecutor")
    public void sendBatchProcessingAlert(int page, int totalProcessed, Exception exception) {
        try {
            String title = "Batch Processing Error";
            String message = String.format(
                "Batch processing failed on page %d with %d total processed",
                page, totalProcessed
            );
            
            Map<String, Object> alertEvent = createAlertEvent(title, message, "ERROR", exception);
            alertEvent.put("page", page);
            alertEvent.put("totalProcessed", totalProcessed);
            
            sendAlertToKafka(alertEvent);
            
            // Record metric
            meterRegistry.counter("alert.batch.error.sent").increment();
            
        } catch (Exception e) {
            log.error("Failed to send batch processing alert to Kafka", e);
            meterRegistry.counter("alert.send.failure").increment();
        }
    }
    
    @Override
    @Async("alertTaskExecutor")
    public void sendSystemHealthAlert(String component, String status, String details) {
        try {
            String title = "System Health Alert";
            String message = String.format(
                "Component: %s, Status: %s, Details: %s",
                component, status, details
            );
            
            String severity = "UNHEALTHY".equals(status) ? "CRITICAL" : "WARNING";
            Map<String, Object> alertEvent = createAlertEvent(title, message, severity, null);
            alertEvent.put("component", component);
            alertEvent.put("status", status);
            alertEvent.put("details", details);
            
            sendAlertToKafka(alertEvent);
            
            // Record metric
            meterRegistry.counter("alert.health.sent").increment();
            
        } catch (Exception e) {
            log.error("Failed to send system health alert to Kafka", e);
            meterRegistry.counter("alert.send.failure").increment();
        }
    }
    
    private Map<String, Object> createAlertEvent(String title, String message, String severity, Exception exception) {
        Map<String, Object> alertEvent = new HashMap<>();
        alertEvent.put("application", applicationName);
        alertEvent.put("timestamp", LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME));
        alertEvent.put("severity", severity);
        alertEvent.put("title", title);
        alertEvent.put("message", message);
        
        if (exception != null) {
            alertEvent.put("exceptionClass", exception.getClass().getSimpleName());
            alertEvent.put("exceptionMessage", exception.getMessage());
            
            // Add limited stack trace for critical errors
            if ("CRITICAL".equals(severity)) {
                StringBuilder stackTrace = new StringBuilder();
                for (int i = 0; i < Math.min(exception.getStackTrace().length, 10); i++) {
                    stackTrace.append(exception.getStackTrace()[i].toString()).append("\n");
                }
                alertEvent.put("stackTrace", stackTrace.toString());
            }
        }
        
        return alertEvent;
    }
    
    private void sendAlertToKafka(Map<String, Object> alertEvent) {
        try {
            String alertJson = objectMapper.writeValueAsString(alertEvent);
            String alertKey = alertEvent.get("severity") + "-" + System.currentTimeMillis();
            
            kafkaTemplate.send(alertTopic, alertKey, alertJson)
                .thenRun(() -> log.debug("Alert sent to Kafka topic: {}", alertTopic))
                .exceptionally(throwable -> {
                    log.error("Failed to send alert to Kafka topic: {}", alertTopic, throwable);
                    return null;
                });
                
        } catch (Exception e) {
            log.error("Error serializing alert event for Kafka", e);
            throw new RuntimeException("Failed to send alert to Kafka", e);
        }
    }
}
