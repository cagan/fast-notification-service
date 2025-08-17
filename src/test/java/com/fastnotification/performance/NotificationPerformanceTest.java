package com.fastnotification.performance;

import com.fastnotification.dto.NoteRequest;
import com.fastnotification.util.GatlingTestDataGenerator;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.*;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
@ActiveProfiles("test")
@Slf4j
public class NotificationPerformanceTest {

    @Container
    static MongoDBContainer mongoDBContainer = new MongoDBContainer("mongo:7.0")
            .withExposedPorts(27017);

    @DynamicPropertySource
    static void setProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.data.mongodb.uri", mongoDBContainer::getReplicaSetUrl);
    }

    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private GatlingTestDataGenerator testDataGenerator;

    @Autowired
    private ObjectMapper objectMapper;

    private String getBaseUrl() {
        return "http://localhost:" + port + "/api/notes";
    }

    @Test
    public void testBasicLoadPerformance() throws Exception {
        log.info("Starting Basic Load Performance Test");
        
        int numberOfRequests = 1000;
        int concurrentThreads = 10;
        
        ExecutorService executor = Executors.newFixedThreadPool(concurrentThreads);
        CompletionService<ResponseEntity<String>> completionService = 
            new ExecutorCompletionService<>(executor);
        
        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger errorCount = new AtomicInteger(0);
        AtomicLong totalResponseTime = new AtomicLong(0);
        
        Instant startTime = Instant.now();
        
        // Submit tasks
        for (int i = 0; i < numberOfRequests; i++) {
            completionService.submit(() -> {
                try {
                    Instant requestStart = Instant.now();
                    
                    String noteJson = testDataGenerator.generateRandomNoteJson();
                    HttpHeaders headers = new HttpHeaders();
                    headers.setContentType(MediaType.APPLICATION_JSON);
                    HttpEntity<String> entity = new HttpEntity<>(noteJson, headers);
                    
                    ResponseEntity<String> response = restTemplate.postForEntity(
                        getBaseUrl(), entity, String.class);
                    
                    long responseTime = Duration.between(requestStart, Instant.now()).toMillis();
                    totalResponseTime.addAndGet(responseTime);
                    
                    if (response.getStatusCode().is2xxSuccessful()) {
                        successCount.incrementAndGet();
                    } else {
                        errorCount.incrementAndGet();
                        log.warn("Request failed with status: {}", response.getStatusCode());
                    }
                    
                    return response;
                } catch (Exception e) {
                    errorCount.incrementAndGet();
                    log.error("Request failed with exception", e);
                    return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
                }
            });
        }
        
        // Collect results
        for (int i = 0; i < numberOfRequests; i++) {
            try {
                completionService.take().get(30, TimeUnit.SECONDS);
            } catch (TimeoutException e) {
                log.error("Request timed out");
                errorCount.incrementAndGet();
            }
        }
        
        executor.shutdown();
        executor.awaitTermination(60, TimeUnit.SECONDS);
        
        Instant endTime = Instant.now();
        long totalTime = Duration.between(startTime, endTime).toMillis();
        
        // Calculate metrics
        double averageResponseTime = (double) totalResponseTime.get() / numberOfRequests;
        double throughput = (double) numberOfRequests / (totalTime / 1000.0);
        double successRate = (double) successCount.get() / numberOfRequests * 100;
        
        log.info("=== Basic Load Performance Test Results ===");
        log.info("Total Requests: {}", numberOfRequests);
        log.info("Concurrent Threads: {}", concurrentThreads);
        log.info("Total Time: {} ms", totalTime);
        log.info("Success Count: {}", successCount.get());
        log.info("Error Count: {}", errorCount.get());
        log.info("Success Rate: {:.2f}%", successRate);
        log.info("Average Response Time: {:.2f} ms", averageResponseTime);
        log.info("Throughput: {:.2f} requests/second", throughput);
        
        // Assertions
        assertTrue(successRate >= 95.0, "Success rate should be at least 95%");
        assertTrue(averageResponseTime <= 1000, "Average response time should be less than 1 second");
        assertTrue(throughput >= 10, "Throughput should be at least 10 requests/second");
    }

    @Test
    public void testBatchInsertPerformance() throws Exception {
        log.info("Starting Batch Insert Performance Test");
        
        int batchSize = 10000; // 10K notes per batch
        int numberOfBatches = 10; // Total: 100K notes
        int concurrentBatches = 5;
        
        ExecutorService executor = Executors.newFixedThreadPool(concurrentBatches);
        List<Future<Long>> futures = new ArrayList<>();
        
        Instant startTime = Instant.now();
        
        for (int batch = 0; batch < numberOfBatches; batch++) {
            final int batchNumber = batch;
            futures.add(executor.submit(() -> {
                log.info("Starting batch {}/{}", batchNumber + 1, numberOfBatches);
                
                long batchStartTime = System.currentTimeMillis();
                AtomicInteger batchSuccessCount = new AtomicInteger(0);
                
                List<CompletableFuture<Void>> batchFutures = new ArrayList<>();
                
                for (int i = 0; i < batchSize; i++) {
                    CompletableFuture<Void> future = CompletableFuture.runAsync(() -> {
                        try {
                            String noteJson = testDataGenerator.generateRealisticNoteJson();
                            HttpHeaders headers = new HttpHeaders();
                            headers.setContentType(MediaType.APPLICATION_JSON);
                            HttpEntity<String> entity = new HttpEntity<>(noteJson, headers);
                            
                            ResponseEntity<String> response = restTemplate.postForEntity(
                                getBaseUrl(), entity, String.class);
                            
                            if (response.getStatusCode().is2xxSuccessful()) {
                                batchSuccessCount.incrementAndGet();
                            }
                        } catch (Exception e) {
                            log.debug("Request in batch {} failed: {}", batchNumber, e.getMessage());
                        }
                    });
                    
                    batchFutures.add(future);
                }
                
                // Wait for all requests in this batch
                CompletableFuture.allOf(batchFutures.toArray(new CompletableFuture[0])).join();
                
                long batchTime = System.currentTimeMillis() - batchStartTime;
                log.info("Batch {}/{} completed: {} successful requests in {} ms", 
                    batchNumber + 1, numberOfBatches, batchSuccessCount.get(), batchTime);
                
                return batchTime;
            }));
        }
        
        // Wait for all batches
        long totalBatchTime = 0;
        for (Future<Long> future : futures) {
            totalBatchTime += future.get();
        }
        
        executor.shutdown();
        executor.awaitTermination(300, TimeUnit.SECONDS); // 5 minutes timeout
        
        Instant endTime = Instant.now();
        long totalTime = Duration.between(startTime, endTime).toMillis();
        
        int totalRequests = batchSize * numberOfBatches;
        double throughput = (double) totalRequests / (totalTime / 1000.0);
        
        log.info("=== Batch Insert Performance Test Results ===");
        log.info("Total Requests: {}", totalRequests);
        log.info("Batch Size: {}", batchSize);
        log.info("Number of Batches: {}", numberOfBatches);
        log.info("Concurrent Batches: {}", concurrentBatches);
        log.info("Total Time: {} ms", totalTime);
        log.info("Average Batch Time: {} ms", totalBatchTime / numberOfBatches);
        log.info("Throughput: {:.2f} requests/second", throughput);
        
        // Assertions
        assertTrue(throughput >= 50, "Batch throughput should be at least 50 requests/second");
        assertTrue(totalTime <= 300000, "Total time should be less than 5 minutes");
    }

    @Test
    public void testConcurrentUserSimulation() throws Exception {
        log.info("Starting Concurrent User Simulation Test");
        
        int numberOfUsers = 1000;
        int operationsPerUser = 5; // Each user performs 5 operations
        
        ExecutorService executor = Executors.newFixedThreadPool(numberOfUsers);
        List<Future<UserTestResult>> futures = new ArrayList<>();
        
        Instant startTime = Instant.now();
        
        for (int user = 0; user < numberOfUsers; user++) {
            final int userId = user;
            futures.add(executor.submit(() -> {
                UserTestResult result = new UserTestResult();
                String userIdStr = "perftest_user_" + userId;
                
                try {
                    for (int op = 0; op < operationsPerUser; op++) {
                        // Create Note
                        String noteJson = testDataGenerator.generateRealisticNoteJson()
                            .replace("\"user1\"", "\"" + userIdStr + "\"");
                        HttpHeaders headers = new HttpHeaders();
                        headers.setContentType(MediaType.APPLICATION_JSON);
                        HttpEntity<String> entity = new HttpEntity<>(noteJson, headers);
                        
                        ResponseEntity<String> response = restTemplate.postForEntity(
                            getBaseUrl(), entity, String.class);
                        
                        if (response.getStatusCode().is2xxSuccessful()) {
                            result.successfulOperations++;
                        } else {
                            result.failedOperations++;
                        }
                        
                        // Small delay to simulate real user behavior
                        Thread.sleep(100);
                    }
                } catch (Exception e) {
                    result.failedOperations += (operationsPerUser - result.successfulOperations);
                    log.debug("User {} simulation failed: {}", userId, e.getMessage());
                }
                
                return result;
            }));
        }
        
        // Collect results
        int totalSuccessful = 0;
        int totalFailed = 0;
        
        for (Future<UserTestResult> future : futures) {
            UserTestResult result = future.get(60, TimeUnit.SECONDS);
            totalSuccessful += result.successfulOperations;
            totalFailed += result.failedOperations;
        }
        
        executor.shutdown();
        executor.awaitTermination(120, TimeUnit.SECONDS);
        
        Instant endTime = Instant.now();
        long totalTime = Duration.between(startTime, endTime).toMillis();
        
        int totalOperations = totalSuccessful + totalFailed;
        double successRate = (double) totalSuccessful / totalOperations * 100;
        double throughput = (double) totalOperations / (totalTime / 1000.0);
        
        log.info("=== Concurrent User Simulation Test Results ===");
        log.info("Number of Users: {}", numberOfUsers);
        log.info("Operations per User: {}", operationsPerUser);
        log.info("Total Operations: {}", totalOperations);
        log.info("Successful Operations: {}", totalSuccessful);
        log.info("Failed Operations: {}", totalFailed);
        log.info("Success Rate: {:.2f}%", successRate);
        log.info("Total Time: {} ms", totalTime);
        log.info("Throughput: {:.2f} operations/second", throughput);
        
        // Assertions
        assertTrue(successRate >= 90.0, "Success rate should be at least 90%");
        assertTrue(throughput >= 20, "Throughput should be at least 20 operations/second");
    }

    private static class UserTestResult {
        int successfulOperations = 0;
        int failedOperations = 0;
    }
}