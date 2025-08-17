package com.fastnotification.service;

import com.fastnotification.model.Note;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import io.micrometer.core.annotation.Counted;
import io.micrometer.core.annotation.Timed;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationService {
    
    private final NoteService noteService;
    private final NotificationProducer notificationProducer;
    private final AlertService alertService;
    private final MetricsService metricsService;
    
    @Value("${notification.batch.size:1000}")
    private int batchSize;
    
    @Scheduled(fixedRate = 1000) // Runs every second
    @Timed(value = "notification.batch.processing.time", description = "Time taken to process notification batches")
    @Counted(value = "notification.batch.executions", description = "Number of batch processing executions")
    @RateLimiter(name = "notification-rate-limiter")
    public void checkAndSendNotifications() {
        metricsService.startBatchTimer();
        long startTime = System.nanoTime();
        int page = 0;
        boolean hasMore = true;
        AtomicInteger totalQueued = new AtomicInteger(0);
        
        try {
            while (hasMore) {
                metricsService.startDatabaseTimer();
                Page<Note> notesPage = noteService.getNotesReadyForNotificationPaginated(page, batchSize);
                metricsService.recordDatabaseQuery();
                
                List<Note> notes = notesPage.getContent();
                int currentPage = page;
                
                if (notes.isEmpty()) {
                    hasMore = false;
                    break;
                }
                
                // Send notifications to Kafka asynchronously for parallel processing
                CompletableFuture<Void> batchFuture = notificationProducer.sendBulkNotificationEvents(notes)
                    .thenRun(() -> {
                        int queuedCount = notes.size();
                        totalQueued.addAndGet(queuedCount);
                        log.debug("Successfully queued {} notifications from batch {} to Kafka", queuedCount, currentPage);
                        metricsService.recordKafkaBatchQueued(queuedCount);
                    })
                    .exceptionally(throwable -> {
                        log.error("Error queuing batch {} to Kafka: {}", currentPage, throwable.getMessage(), throwable);
                        metricsService.recordNotificationError();
                        
                        // Send alert for batch queuing error
                        alertService.sendAlert("Batch Queuing Error", 
                                "Error queuing batch " + currentPage + " to Kafka: " + throwable.getMessage(), 
                                AlertService.AlertType.ERROR);
                        return null;
                    });
                
                // Wait for batch to complete before fetching next page
                batchFuture.join();
                
                if (notesPage.isLast() || notesPage.getContent().size() < batchSize) {
                    hasMore = false;
                } else {
                    page++;
                }
            }
            
            // Record successful batch completion
            metricsService.recordNotificationBatchComplete(totalQueued.get());
            
        } catch (Exception e) {
            log.error("Error in checkAndSendNotifications", e);
            metricsService.recordNotificationError();
            
            // Send alert for critical error
            alertService.sendAlert("Critical Notification Queuing Error", 
                    "Error in checkAndSendNotifications: " + e.getMessage(), 
                    AlertService.AlertType.CRITICAL);
        } finally {
            // Record batch processing time
            long endTime = System.nanoTime();
            double durationMs = (endTime - startTime) / 1_000_000.0;
            log.debug("Queued {} notifications to Kafka in {:.2f}ms", totalQueued.get(), durationMs);
        }
    }
    
    /**
     * Manual trigger method for sending a single notification event to Kafka
     * Used for immediate notification needs or manual retries
     */
    @Timed(value = "notification.manual.send.time", description = "Time taken to manually send a notification")
    @Counted(value = "notification.manual.attempts", description = "Number of manual notification attempts")
    @RateLimiter(name = "notification-rate-limiter")
    public CompletableFuture<Void> queueNotificationManually(Note note) {
        log.info("Manually queuing notification for note: {}", note.getId());
        
        return notificationProducer.sendNotificationEvent(note)
            .thenRun(() -> {
                log.debug("Successfully queued manual notification for note: {}", note.getId());
                metricsService.recordManualNotificationQueued();
            })
            .exceptionally(throwable -> {
                log.error("Error queuing manual notification for note: {}", note.getId(), throwable);
                metricsService.recordNotificationError();
                
                alertService.sendAlert("Manual Notification Queuing Failed", 
                    "Failed to queue manual notification for note: " + note.getId(), 
                    AlertService.AlertType.ERROR);
                
                throw new RuntimeException("Failed to queue manual notification", throwable);
            });
    }
}
