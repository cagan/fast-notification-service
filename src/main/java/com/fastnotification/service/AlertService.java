package com.fastnotification.service;

import com.fastnotification.model.Note;

public interface AlertService {
    
    enum AlertType {
        INFO, WARNING, ERROR, CRITICAL, SUCCESS
    }
    
    /**
     * Send a general alert with specified type
     * @param title Alert title
     * @param message Alert message
     * @param type Type of alert
     */
    void sendAlert(String title, String message, AlertType type);
    
    /**
     * Send critical alert for notification failures
     */
    void sendCriticalAlert(String title, String message, Exception exception);
    
    /**
     * Send warning alert for batch processing issues
     */
    void sendWarningAlert(String title, String message);
    
    /**
     * Send notification failure alert with note details
     */
    void sendNotificationFailureAlert(Note note, Exception exception, int retryCount);
    
    /**
     * Send batch processing failure alert
     */
    void sendBatchProcessingAlert(int page, int totalProcessed, Exception exception);
    
    /**
     * Send system health alert
     */
    void sendSystemHealthAlert(String component, String status, String details);
}
