package com.fastnotification.service;

import com.fastnotification.model.Note;
import com.fastnotification.repository.NoteRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CompletableFuture;

@Service
@RequiredArgsConstructor
@Slf4j
public class BatchNotificationProcessor {

    private final NoteRepository noteRepository;
    private final NotificationRetryService notificationRetryService;
    private final MetricsService metricsService;
    private final AlertService alertService;

    @Async("notificationTaskExecutor")
    public CompletableFuture<Void> processBatch(List<Note> notes) {
        return CompletableFuture.runAsync(() -> {
            try {
                int successCount = 0;
                int errorCount = 0;
                
                for (Note note : notes) {
                    try {
                        // Send notification
                        notificationRetryService.sendNotificationWithRetry(note);
                        
                        // Mark as processed
                        note.setNotified(true);
                        note.setProcessing(false);
                        note.setNotifiedAt(LocalDateTime.now());
                        
                        successCount++;
                        
                    } catch (Exception e) {
                        log.error("Error sending notification for note: {}", note.getId(), e);
                        note.setProcessing(false);
                        errorCount++;
                    }
                }
                
                // Batch update to database
                if (!notes.isEmpty()) {
                    noteRepository.saveAll(notes);
                }
                
                // Record metrics
                metricsService.recordNotificationSuccess(successCount);
                if (errorCount > 0) {
                    metricsService.recordBatchNotificationErrors(errorCount);
                }
                
                log.info("Processed batch of {} notifications. Success: {}, Errors: {}", 
                    notes.size(), successCount, errorCount);
                
            } catch (Exception e) {
                log.error("Error processing notification batch", e);
                alertService.sendAlert("Batch Processing Error", 
                    "Failed to process notification batch: " + e.getMessage(), 
                    AlertService.AlertType.ERROR);
                throw new RuntimeException("Failed to process notification batch", e);
            }
        });
    }
}