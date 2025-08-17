package com.fastnotification.service;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.lang.management.ThreadMXBean;
import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicLong;

@Service
@RequiredArgsConstructor
@Slf4j
public class MetricsService {
    
    private final MeterRegistry meterRegistry;
    private final MongoTemplate mongoTemplate;
    private final ThreadPoolTaskExecutor notificationTaskExecutor;
    private final NoteService noteService;
    
    // Custom metrics
    private final AtomicLong activeNotifications = new AtomicLong(0);
    private final AtomicLong pendingNotifications = new AtomicLong(0);
    private final AtomicLong databaseConnections = new AtomicLong(0);
    
    // Counters
    private Counter notificationSuccessCounter;
    private Counter notificationFailureCounter;
    private Counter databaseQueryCounter;
    private Counter threadPoolRejectionCounter;
    private Counter kafkaProducerAttemptsCounter;
    private Counter kafkaProducerSuccessCounter;
    private Counter kafkaProducerErrorsCounter;
    private Counter kafkaConsumerAttemptsCounter;
    private Counter kafkaConsumerSuccessCounter;
    private Counter kafkaConsumerErrorsCounter;
    private Counter manualNotificationQueuedCounter;
    private Counter dlqProcessingAttemptsCounter;
    private Counter dlqProcessingSuccessCounter;
    private Counter dlqProcessingErrorsCounter;
    private Counter circuitBreakerOpenEventsCounter;
    
    // Timers
    private Timer databaseQueryTimer;
    private Timer notificationProcessingTimer;
    private Timer batchProcessingTimer;
    
    // Timers
    private Timer.Sample batchTimerSample;
    private Timer.Sample dbTimerSample;
    
    @PostConstruct
    public void initializeMetrics() {
        // Initialize counters
        notificationSuccessCounter = Counter.builder("notification.success.total")
            .description("Total successful notifications")
            .register(meterRegistry);
            
        notificationFailureCounter = Counter.builder("notification.failure.total")
            .description("Total failed notifications")
            .register(meterRegistry);
            
        databaseQueryCounter = Counter.builder("database.query.total")
            .description("Total database queries")
            .register(meterRegistry);
            
        threadPoolRejectionCounter = Counter.builder("threadpool.rejection.total")
            .description("Total thread pool rejections")
            .register(meterRegistry);
            
        // Kafka metrics
        kafkaProducerAttemptsCounter = Counter.builder("kafka.producer.attempts.total")
            .description("Total Kafka producer attempts")
            .register(meterRegistry);
            
        kafkaProducerSuccessCounter = Counter.builder("kafka.producer.success.total")
            .description("Total successful Kafka producer sends")
            .register(meterRegistry);
            
        kafkaProducerErrorsCounter = Counter.builder("kafka.producer.errors.total")
            .description("Total Kafka producer errors")
            .register(meterRegistry);
            
        kafkaConsumerAttemptsCounter = Counter.builder("kafka.consumer.attempts.total")
            .description("Total Kafka consumer attempts")
            .register(meterRegistry);
            
        kafkaConsumerSuccessCounter = Counter.builder("kafka.consumer.success.total")
            .description("Total successful Kafka consumer processes")
            .register(meterRegistry);
            
        kafkaConsumerErrorsCounter = Counter.builder("kafka.consumer.errors.total")
            .description("Total Kafka consumer errors")
            .register(meterRegistry);
            
        manualNotificationQueuedCounter = Counter.builder("notification.manual.queued.total")
            .description("Total manually queued notifications")
            .register(meterRegistry);
            
        dlqProcessingAttemptsCounter = Counter.builder("dlq.processing.attempts.total")
            .description("Total DLQ processing attempts")
            .register(meterRegistry);
            
        dlqProcessingSuccessCounter = Counter.builder("dlq.processing.success.total")
            .description("Total successful DLQ processing")
            .register(meterRegistry);
            
        dlqProcessingErrorsCounter = Counter.builder("dlq.processing.errors.total")
            .description("Total DLQ processing errors")
            .register(meterRegistry);
            
        circuitBreakerOpenEventsCounter = Counter.builder("circuit.breaker.open.events.total")
            .description("Total circuit breaker open events")
            .register(meterRegistry);
        
        // Initialize timers
        databaseQueryTimer = Timer.builder("database.query.duration")
            .description("Database query execution time")
            .register(meterRegistry);
            
        notificationProcessingTimer = Timer.builder("notification.processing.duration")
            .description("Individual notification processing time")
            .register(meterRegistry);
            
        batchProcessingTimer = Timer.builder("batch.processing.duration")
            .description("Batch processing time")
            .register(meterRegistry);
        
        // Initialize gauges
        initializeGauges();
    }
    
    private void initializeGauges() {
        // Thread pool metrics
        Gauge.builder("threadpool.active.threads", notificationTaskExecutor, ThreadPoolTaskExecutor::getActiveCount)
            .description("Number of active threads in notification pool")
            .register(meterRegistry);
            
        Gauge.builder("threadpool.pool.size", notificationTaskExecutor, ThreadPoolTaskExecutor::getPoolSize)
            .description("Current thread pool size")
            .register(meterRegistry);
            
        Gauge.builder("threadpool.queue.size", notificationTaskExecutor, 
                executor -> executor.getThreadPoolExecutor().getQueue().size())
            .description("Thread pool queue size")
            .register(meterRegistry);
        
        // Memory metrics
        MemoryMXBean memoryBean = ManagementFactory.getMemoryMXBean();
        Gauge.builder("jvm.memory.used", memoryBean, bean -> bean.getHeapMemoryUsage().getUsed())
            .description("Used JVM memory")
            .register(meterRegistry);
            
        Gauge.builder("jvm.memory.max", memoryBean, bean -> bean.getHeapMemoryUsage().getMax())
            .description("Max JVM memory")
            .register(meterRegistry);
        
        // Thread metrics
        ThreadMXBean threadBean = ManagementFactory.getThreadMXBean();
        Gauge.builder("jvm.threads.live", threadBean, ThreadMXBean::getThreadCount)
            .description("Live JVM threads")
            .register(meterRegistry);
            
        Gauge.builder("jvm.threads.daemon", threadBean, ThreadMXBean::getDaemonThreadCount)
            .description("Daemon JVM threads")
            .register(meterRegistry);
        
        // Custom business metrics
        Gauge.builder("notification.active.count", activeNotifications, AtomicLong::get)
            .description("Currently active notifications")
            .register(meterRegistry);
            
        Gauge.builder("notification.pending.count", pendingNotifications, AtomicLong::get)
            .description("Pending notifications in queue")
            .register(meterRegistry);
            
        Gauge.builder("database.connections.active", databaseConnections, AtomicLong::get)
            .description("Active database connections")
            .register(meterRegistry);
    }
    
    // Scheduled metrics collection
    @Scheduled(fixedRate = 5000) // Every 5 seconds
    public void collectSystemMetrics() {
        try {
            // Update pending notifications count
            long pendingCount = getPendingNotificationsCount();
            pendingNotifications.set(pendingCount);
            
            // Update database metrics
            updateDatabaseMetrics();
            
            // Log key metrics
            logKeyMetrics();
            
        } catch (Exception e) {
            log.error("Error collecting system metrics", e);
        }
    }
    
    private long getPendingNotificationsCount() {
        try {
            return noteService.countNotesReadyForNotification();
        } catch (Exception e) {
            log.error("Error getting pending notifications count", e);
            return 0;
        }
    }
    
    private void updateDatabaseMetrics() {
        // MongoDB connection metrics
        try {
            // This is a simplified approach - in production you'd use MongoDB's built-in metrics
            long connectionCount = getMongoConnectionCount();
            databaseConnections.set(connectionCount);
        } catch (Exception e) {
            log.error("Error updating database metrics", e);
        }
    }
    
    private long getMongoConnectionCount() {
        // Simplified - in production use MongoDB driver metrics
        return 1; // Placeholder
    }
    
    private void logKeyMetrics() {
        if (log.isDebugEnabled()) {
            log.debug("=== SYSTEM METRICS ===");
            log.debug("Active Threads: {}", notificationTaskExecutor.getActiveCount());
            log.debug("Pool Size: {}", notificationTaskExecutor.getPoolSize());
            log.debug("Queue Size: {}", notificationTaskExecutor.getThreadPoolExecutor().getQueue().size());
            log.debug("Pending Notifications: {}", pendingNotifications.get());
            log.debug("Active Notifications: {}", activeNotifications.get());
            log.debug("======================");
        }
    }
    
    // Public methods for recording metrics
    public void startBatchTimer() {
        this.batchTimerSample = Timer.start(meterRegistry);
    }
    
    public void startDatabaseTimer() {
        this.dbTimerSample = Timer.start(meterRegistry);
    }
    
    public void recordBatchProcessingTime(long startTime) {
        if (batchTimerSample != null) {
            batchTimerSample.stop(batchProcessingTimer);
        }
    }
    
    public void recordNotificationSuccess() {
        notificationSuccessCounter.increment();
    }
    
    public void recordNotificationSuccess(int count) {
        notificationSuccessCounter.increment(count);
    }
    
    public void recordNotificationError() {
        notificationFailureCounter.increment();
    }
    
    public void recordBatchNotificationErrors(int errorCount) {
        notificationFailureCounter.increment(errorCount);
    }
    
    public void recordDatabaseQuery() {
        databaseQueryCounter.increment();
        if (dbTimerSample != null) {
            dbTimerSample.stop(databaseQueryTimer);
        }
    }
    
    public void recordNotificationStart() {
        activeNotifications.incrementAndGet();
    }
    
    public void incrementActiveNotifications() {
        activeNotifications.incrementAndGet();
    }
    
    public void decrementActiveNotifications() {
        activeNotifications.decrementAndGet();
    }
    
    public void recordNotificationBatchComplete(int count) {
        // Record batch completion metrics
        meterRegistry.counter("notification.batch.completed").increment();
        meterRegistry.summary("notification.batch.size").record(count);
    }
    
    // Kafka Producer metrics
    public void incrementKafkaProducerAttempts() {
        kafkaProducerAttemptsCounter.increment();
    }
    
    public void incrementKafkaProducerSuccess() {
        kafkaProducerSuccessCounter.increment();
    }
    
    public void incrementKafkaProducerErrors() {
        kafkaProducerErrorsCounter.increment();
    }
    
    public void recordKafkaBulkSend(int count) {
        meterRegistry.counter("kafka.producer.bulk.sent").increment();
        meterRegistry.summary("kafka.producer.bulk.size").record(count);
    }
    
    public void recordKafkaBatchQueued(int count) {
        meterRegistry.counter("kafka.producer.batch.queued").increment();
        meterRegistry.summary("kafka.producer.batch.queued.size").record(count);
    }
    
    // Kafka Consumer metrics
    public void incrementKafkaConsumerAttempts() {
        kafkaConsumerAttemptsCounter.increment();
    }
    
    public void incrementKafkaConsumerSuccess() {
        kafkaConsumerSuccessCounter.increment();
    }
    
    public void incrementKafkaConsumerSuccess(int count) {
        kafkaConsumerSuccessCounter.increment(count);
    }
    
    public void incrementKafkaConsumerErrors() {
        kafkaConsumerErrorsCounter.increment();
    }
    
    // Manual notification metrics
    public void recordManualNotificationQueued() {
        manualNotificationQueuedCounter.increment();
    }
    
    // DLQ metrics
    public void incrementDLQProcessingAttempts() {
        dlqProcessingAttemptsCounter.increment();
    }
    
    public void incrementDLQProcessingSuccess() {
        dlqProcessingSuccessCounter.increment();
    }
    
    public void incrementDLQProcessingErrors() {
        dlqProcessingErrorsCounter.increment();
    }
    
    // Circuit breaker metrics
    public void incrementCircuitBreakerOpenEvents() {
        circuitBreakerOpenEventsCounter.increment();
    }
    
    // Performance analysis methods
    public void analyzePerformance() {
        log.info("=== PERFORMANCE ANALYSIS ===");
        
        // Thread pool analysis
        int activeThreads = notificationTaskExecutor.getActiveCount();
        int maxThreads = notificationTaskExecutor.getMaxPoolSize();
        double threadUtilization = (double) activeThreads / maxThreads * 100;
        
        log.info("Thread Pool Utilization: {:.2f}% ({}/{})", threadUtilization, activeThreads, maxThreads);
        
        if (threadUtilization > 80) {
            log.warn("HIGH THREAD UTILIZATION! Consider increasing thread pool size.");
        }
        
        // Queue analysis
        int queueSize = notificationTaskExecutor.getThreadPoolExecutor().getQueue().size();
        int queueCapacity = notificationTaskExecutor.getThreadPoolExecutor().getQueue().remainingCapacity() + queueSize;
        double queueUtilization = (double) queueSize / queueCapacity * 100;
        
        log.info("Queue Utilization: {:.2f}% ({}/{})", queueUtilization, queueSize, queueCapacity);
        
        if (queueUtilization > 70) {
            log.warn("HIGH QUEUE UTILIZATION! Consider increasing queue capacity or thread pool size.");
        }
        
        // Memory analysis
        MemoryMXBean memoryBean = ManagementFactory.getMemoryMXBean();
        long usedMemory = memoryBean.getHeapMemoryUsage().getUsed();
        long maxMemory = memoryBean.getHeapMemoryUsage().getMax();
        double memoryUtilization = (double) usedMemory / maxMemory * 100;
        
        log.info("Memory Utilization: {:.2f}% ({} MB / {} MB)", 
            memoryUtilization, usedMemory / 1024 / 1024, maxMemory / 1024 / 1024);
        
        if (memoryUtilization > 80) {
            log.warn("HIGH MEMORY UTILIZATION! Consider increasing heap size or optimizing memory usage.");
        }
        
        log.info("============================");
    }
    
    @Scheduled(fixedRate = 60000) // Every minute
    public void performanceAnalysis() {
        analyzePerformance();
    }
}
