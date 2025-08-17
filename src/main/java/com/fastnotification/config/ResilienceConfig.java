package com.fastnotification.config;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import io.github.resilience4j.core.IntervalFunction;
import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.ratelimiter.RateLimiterConfig;
import io.github.resilience4j.bulkhead.Bulkhead;
import io.github.resilience4j.bulkhead.BulkheadConfig;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

@Configuration
public class ResilienceConfig {

    @Bean
    public CircuitBreaker notificationProcessingCircuitBreaker() {
        CircuitBreakerConfig config = CircuitBreakerConfig.custom()
                .slidingWindowType(CircuitBreakerConfig.SlidingWindowType.COUNT_BASED)
                .slidingWindowSize(100) // Last 100 calls
                .minimumNumberOfCalls(10) // Minimum 10 calls before calculating failure rate
                .failureRateThreshold(50.0f) // Open circuit if 50% failures
                .waitDurationInOpenState(Duration.ofSeconds(30)) // Wait 30s before half-open
                .permittedNumberOfCallsInHalfOpenState(5) // Allow 5 calls in half-open state
                .slowCallRateThreshold(50.0f) // Consider slow if 50% calls are slow
                .slowCallDurationThreshold(Duration.ofSeconds(5)) // Calls > 5s are slow
                .build();

        return CircuitBreaker.of("notification-processing", config);
    }

    @Bean
    public CircuitBreaker externalServiceCircuitBreaker() {
        CircuitBreakerConfig config = CircuitBreakerConfig.custom()
                .slidingWindowType(CircuitBreakerConfig.SlidingWindowType.COUNT_BASED)
                .slidingWindowSize(50)
                .minimumNumberOfCalls(5)
                .failureRateThreshold(60.0f) // More lenient for external services
                .waitDurationInOpenState(Duration.ofSeconds(60)) // Longer wait for external services
                .permittedNumberOfCallsInHalfOpenState(3)
                .slowCallRateThreshold(70.0f)
                .slowCallDurationThreshold(Duration.ofSeconds(10)) // External services can be slower
                .build();

        return CircuitBreaker.of("external-service", config);
    }

    @Bean
    public Retry notificationRetry() {
        RetryConfig config = RetryConfig.custom()
                .maxAttempts(3)
                .intervalFunction(IntervalFunction.ofExponentialBackoff(Duration.ofSeconds(1), 2.0)) // Exponential backoff: 1s, 2s, 4s
                .retryOnException(throwable -> {
                    // Retry on specific exceptions
                    return throwable instanceof RuntimeException || 
                           throwable instanceof java.io.IOException ||
                           throwable instanceof java.util.concurrent.TimeoutException;
                })
                .build();

        return Retry.of("notification-retry", config);
    }

    @Bean
    public Retry externalServiceRetry() {
        RetryConfig config = RetryConfig.custom()
                .maxAttempts(5) // More retries for external services
                .intervalFunction(IntervalFunction.ofExponentialBackoff(Duration.ofSeconds(2), 1.5)) // Slower exponential backoff
                .retryOnException(throwable -> {
                    return throwable instanceof RuntimeException || 
                           throwable instanceof java.io.IOException ||
                           throwable instanceof java.util.concurrent.TimeoutException;
                })
                .build();

        return Retry.of("external-service-retry", config);
    }

    @Bean
    public RateLimiter notificationRateLimiter() {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(1000) // 1000 requests per period
                .limitRefreshPeriod(Duration.ofSeconds(1)) // Refresh every second
                .timeoutDuration(Duration.ofSeconds(5)) // Wait max 5s for permission
                .build();

        return RateLimiter.of("notification-rate-limiter", config);
    }

    @Bean
    public RateLimiter apiRateLimiter() {
        RateLimiterConfig config = RateLimiterConfig.custom()
                .limitForPeriod(100) // 100 API requests per period
                .limitRefreshPeriod(Duration.ofSeconds(1)) // Refresh every second
                .timeoutDuration(Duration.ofSeconds(2)) // Quick timeout for API
                .build();

        return RateLimiter.of("api-rate-limiter", config);
    }

    @Bean
    public Bulkhead notificationBulkhead() {
        BulkheadConfig config = BulkheadConfig.custom()
                .maxConcurrentCalls(50) // Max 50 concurrent notification calls
                .maxWaitDuration(Duration.ofSeconds(10)) // Wait max 10s for slot
                .build();

        return Bulkhead.of("notification-bulkhead", config);
    }

    @Bean
    public Bulkhead externalServiceBulkhead() {
        BulkheadConfig config = BulkheadConfig.custom()
                .maxConcurrentCalls(10) // Limit external service calls
                .maxWaitDuration(Duration.ofSeconds(5)) // Quick timeout for external services
                .build();

        return Bulkhead.of("external-service-bulkhead", config);
    }
}