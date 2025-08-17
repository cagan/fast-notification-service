package com.fastnotification.performance;

import com.fastnotification.util.GatlingTestDataGenerator;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.*;
import org.springframework.test.context.TestPropertySource;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = {
    "spring.data.mongodb.host=localhost",
    "spring.data.mongodb.port=27017",
    "spring.data.mongodb.database=test_db",
    "logging.level.com.fastnotification=INFO"
})
@Slf4j
public class SimplePerformanceTest {

    @LocalServerPort
    private int port;

    private final TestRestTemplate restTemplate = new TestRestTemplate();
    private final GatlingTestDataGenerator testDataGenerator = new GatlingTestDataGenerator();

    private String getBaseUrl() {
        return "http://localhost:" + port + "/api/notes";
    }

    @Test
    public void testConcurrentNoteCreation() throws Exception {
        log.info("🚀 Starting Concurrent Note Creation Performance Test");
        
        int numberOfRequests = 5000; // 5K requests
        int concurrentThreads = 50;   // 50 concurrent threads
        
        ExecutorService executor = Executors.newFixedThreadPool(concurrentThreads);
        CompletionService<TestResult> completionService = 
            new ExecutorCompletionService<>(executor);
        
        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger errorCount = new AtomicInteger(0);
        AtomicLong totalResponseTime = new AtomicLong(0);
        AtomicLong maxResponseTime = new AtomicLong(0);
        AtomicLong minResponseTime = new AtomicLong(Long.MAX_VALUE);
        
        Instant startTime = Instant.now();
        
        // Submit concurrent tasks
        for (int i = 0; i < numberOfRequests; i++) {
            final int requestId = i;
            completionService.submit(() -> {
                Instant requestStart = Instant.now();
                
                try {
                    String noteJson = testDataGenerator.generateRealisticNoteJson();
                    HttpHeaders headers = new HttpHeaders();
                    headers.setContentType(MediaType.APPLICATION_JSON);
                    HttpEntity<String> entity = new HttpEntity<>(noteJson, headers);
                    
                    ResponseEntity<String> response = restTemplate.postForEntity(
                        getBaseUrl(), entity, String.class);
                    
                    long responseTime = Duration.between(requestStart, Instant.now()).toMillis();
                    totalResponseTime.addAndGet(responseTime);
                    
                    // Update min/max response times
                    updateMin(minResponseTime, responseTime);
                    updateMax(maxResponseTime, responseTime);
                    
                    TestResult result = new TestResult();
                    result.requestId = requestId;
                    result.responseTime = responseTime;
                    result.success = response.getStatusCode().is2xxSuccessful();
                    result.statusCode = response.getStatusCode().value();
                    
                    if (result.success) {
                        successCount.incrementAndGet();
                    } else {
                        errorCount.incrementAndGet();
                        log.warn("Request {} failed with status: {}", requestId, response.getStatusCode());
                    }
                    
                    return result;
                    
                } catch (Exception e) {
                    errorCount.incrementAndGet();
                    log.error("Request {} failed with exception: {}", requestId, e.getMessage());
                    
                    TestResult result = new TestResult();
                    result.requestId = requestId;
                    result.success = false;
                    result.responseTime = Duration.between(requestStart, Instant.now()).toMillis();
                    result.error = e.getMessage();
                    
                    return result;
                }
            });
        }
        
        // Collect all results
        for (int i = 0; i < numberOfRequests; i++) {
            try {
                TestResult result = completionService.take().get(60, TimeUnit.SECONDS);
                if (i % 1000 == 0) {
                    log.info("Completed {} requests", i + 1);
                }
            } catch (TimeoutException e) {
                log.error("Request timed out");
                errorCount.incrementAndGet();
            }
        }
        
        executor.shutdown();
        boolean terminated = executor.awaitTermination(120, TimeUnit.SECONDS);
        
        Instant endTime = Instant.now();
        long totalTime = Duration.between(startTime, endTime).toMillis();
        
        // Calculate performance metrics
        double averageResponseTime = (double) totalResponseTime.get() / numberOfRequests;
        double throughput = (double) numberOfRequests / (totalTime / 1000.0);
        double successRate = (double) successCount.get() / numberOfRequests * 100;
        long actualMinResponseTime = minResponseTime.get() == Long.MAX_VALUE ? 0 : minResponseTime.get();
        
        // Print detailed results
        log.info("=================================================================");
        log.info("📊 CONCURRENT NOTE CREATION PERFORMANCE TEST RESULTS");
        log.info("=================================================================");
        log.info("📈 Test Configuration:");
        log.info("   • Total Requests: {}", numberOfRequests);
        log.info("   • Concurrent Threads: {}", concurrentThreads);
        log.info("   • Target URL: {}", getBaseUrl());
        log.info("");
        log.info("⏱️  Timing Results:");
        log.info("   • Total Execution Time: {} ms ({:.2f} seconds)", totalTime, totalTime / 1000.0);
        log.info("   • Average Response Time: {:.2f} ms", averageResponseTime);
        log.info("   • Min Response Time: {} ms", actualMinResponseTime);
        log.info("   • Max Response Time: {} ms", maxResponseTime.get());
        log.info("");
        log.info("📊 Success Metrics:");
        log.info("   • Successful Requests: {}", successCount.get());
        log.info("   • Failed Requests: {}", errorCount.get());
        log.info("   • Success Rate: {:.2f}%", successRate);
        log.info("");
        log.info("🚀 Performance Metrics:");
        log.info("   • Throughput: {:.2f} requests/second", throughput);
        log.info("   • Avg Requests per Thread: {:.2f}", (double) numberOfRequests / concurrentThreads);
        log.info("   • Executor Terminated: {}", terminated);
        log.info("=================================================================");
        
        // Performance assertions
        assertTrue(terminated, "Executor should terminate properly");
        assertTrue(successRate >= 85.0, 
            String.format("Success rate should be at least 85%%, but was %.2f%%", successRate));
        assertTrue(averageResponseTime <= 3000, 
            String.format("Average response time should be less than 3 seconds, but was %.2f ms", averageResponseTime));
        assertTrue(throughput >= 5, 
            String.format("Throughput should be at least 5 req/sec, but was %.2f", throughput));
        
        log.info("✅ All performance benchmarks passed!");
    }

    @Test
    public void testHighVolumeDataGeneration() throws Exception {
        log.info("🔥 Starting High Volume Data Generation Test");
        
        int totalNotes = 100000; // 100K notes
        int batchSize = 10000;   // 10K per batch
        int numberOfBatches = totalNotes / batchSize;
        
        Instant startTime = Instant.now();
        
        for (int batch = 0; batch < numberOfBatches; batch++) {
            log.info("Generating batch {}/{} ({} notes)", batch + 1, numberOfBatches, batchSize);
            
            Instant batchStart = Instant.now();
            
            // Generate notes in parallel
            CompletableFuture<Void>[] futures = new CompletableFuture[batchSize];
            for (int i = 0; i < batchSize; i++) {
                futures[i] = CompletableFuture.runAsync(() -> {
                    String note = testDataGenerator.generateRealisticNoteJson();
                    assertNotNull(note, "Generated note should not be null");
                    assertTrue(note.contains("userId"), "Note should contain userId");
                    assertTrue(note.contains("title"), "Note should contain title");
                    assertTrue(note.contains("content"), "Note should contain content");
                });
            }
            
            // Wait for batch completion
            CompletableFuture.allOf(futures).get(30, TimeUnit.SECONDS);
            
            long batchTime = Duration.between(batchStart, Instant.now()).toMillis();
            double batchThroughput = (double) batchSize / (batchTime / 1000.0);
            
            log.info("Batch {}/{} completed in {} ms (throughput: {:.2f} notes/sec)", 
                batch + 1, numberOfBatches, batchTime, batchThroughput);
        }
        
        Instant endTime = Instant.now();
        long totalTime = Duration.between(startTime, endTime).toMillis();
        double overallThroughput = (double) totalNotes / (totalTime / 1000.0);
        
        log.info("=================================================================");
        log.info("📊 HIGH VOLUME DATA GENERATION TEST RESULTS");
        log.info("=================================================================");
        log.info("📈 Generation Stats:");
        log.info("   • Total Notes Generated: {}", totalNotes);
        log.info("   • Batch Size: {}", batchSize);
        log.info("   • Number of Batches: {}", numberOfBatches);
        log.info("   • Total Time: {} ms ({:.2f} seconds)", totalTime, totalTime / 1000.0);
        log.info("   • Overall Throughput: {:.2f} notes/second", overallThroughput);
        log.info("   • Memory Usage: ~{:.2f} MB", (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) / 1024.0 / 1024.0);
        log.info("=================================================================");
        
        // Assertions
        assertTrue(overallThroughput >= 1000, 
            String.format("Should generate at least 1000 notes/sec, but was %.2f", overallThroughput));
        assertTrue(totalTime <= 120000, 
            String.format("Should complete within 2 minutes, but took %d ms", totalTime));
            
        log.info("✅ High volume data generation test passed!");
    }

    private void updateMin(AtomicLong currentMin, long newValue) {
        currentMin.updateAndGet(min -> Math.min(min, newValue));
    }
    
    private void updateMax(AtomicLong currentMax, long newValue) {
        currentMax.updateAndGet(max -> Math.max(max, newValue));
    }

    private static class TestResult {
        int requestId;
        long responseTime;
        boolean success;
        int statusCode;
        String error;
    }
}