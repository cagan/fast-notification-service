package com.fastnotification.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Configuration;
import org.springframework.retry.annotation.EnableRetry;

@Configuration
@EnableRetry
@Slf4j
public class RetryConfig {
    
    // Retry configuration is handled via @Retryable annotations
    // in the NotificationRetryService class
    
}