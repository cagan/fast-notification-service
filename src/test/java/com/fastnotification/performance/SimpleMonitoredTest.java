package com.fastnotification.performance;

import com.fastnotification.monitoring.SimpleReportGenerator;
import com.fastnotification.util.GatlingTestDataGenerator;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

@Slf4j
public class SimpleMonitoredTest {

    private static SimpleReportGenerator reportGenerator;
    private final GatlingTestDataGenerator testDataGenerator = new GatlingTestDataGenerator();

    @BeforeAll
    static void setupReporting() {
        reportGenerator = new SimpleReportGenerator();
        log.info("📊 Simple performance monitoring initialized");
    }

    @AfterAll
    static void generateFinalReports() {
        if (reportGenerator != null) {
            reportGenerator.generateReports();
            log.info("🎉 Performance reports generated! Check target/performance-reports/");
        }
    }

    @Test
    public void testQuickPerformanceCheck() throws Exception {
        log.info("⚡ Starting Quick Performance Check");
        
        Instant startTime = Instant.now();
        boolean testSuccess = false;
        int totalProcessed = 0;
        
        try {
            int targetNotes = 50_000; // 50K notes for quick test
            int batchSize = 10_000;
            int batches = targetNotes / batchSize;
            
            ExecutorService executor = Executors.newFixedThreadPool(8);
            AtomicInteger processedCount = new AtomicInteger(0);
            
            log.info("🎯 Target: {} notes in {} batches", targetNotes, batches);
            
            try {
                for (int batch = 0; batch < batches; batch++) {
                    CompletableFuture<Void>[] futures = new CompletableFuture[batchSize];
                    
                    for (int i = 0; i < batchSize; i++) {
                        futures[i] = CompletableFuture.runAsync(() -> {
                            String note = testDataGenerator.generateRealisticNoteJson();
                            assertNotNull(note);
                            processedCount.incrementAndGet();
                        }, executor);
                    }
                    
                    CompletableFuture.allOf(futures).get(30, TimeUnit.SECONDS);
                    log.info("✅ Batch {}/{} completed", batch + 1, batches);
                }
                
                totalProcessed = processedCount.get();
                assertEquals(targetNotes, totalProcessed);
                testSuccess = true;
                
            } finally {
                executor.shutdown();
                executor.awaitTermination(60, TimeUnit.SECONDS);
            }
            
        } catch (Exception e) {
            log.error("❌ Quick performance test failed", e);
            throw e;
        } finally {
            long duration = Duration.between(startTime, Instant.now()).toMillis();
            double throughput = (double) totalProcessed / (duration / 1000.0);
            
            reportGenerator.addTestResult(
                "Quick_Performance_Check",
                testSuccess,
                duration,
                totalProcessed,
                throughput,
                String.format("50K notes generation in %d batches", totalProcessed / 10000)
            );
            
            log.info("📊 Quick test completed: {} notes in {} ms ({:.2f} notes/sec)", 
                totalProcessed, duration, throughput);
        }
    }

    @Test
    public void testScalabilityTest() throws Exception {
        log.info("📈 Starting Scalability Test");
        
        int[] testSizes = {1000, 5000, 10000, 20000};
        
        for (int testSize : testSizes) {
            Instant startTime = Instant.now();
            boolean testSuccess = false;
            int totalProcessed = 0;
            
            try {
                log.info("🧪 Testing with {} notes", testSize);
                
                ExecutorService executor = Executors.newFixedThreadPool(
                    Math.min(testSize / 1000, Runtime.getRuntime().availableProcessors())
                );
                AtomicInteger processedCount = new AtomicInteger(0);
                
                try {
                    CompletableFuture<Void>[] futures = new CompletableFuture[testSize];
                    
                    for (int i = 0; i < testSize; i++) {
                        futures[i] = CompletableFuture.runAsync(() -> {
                            String note = testDataGenerator.generateRealisticNoteJson();
                            assertNotNull(note);
                            
                            // Simulate processing time
                            try {
                                Thread.sleep(1);
                            } catch (InterruptedException e) {
                                Thread.currentThread().interrupt();
                            }
                            
                            processedCount.incrementAndGet();
                        }, executor);
                    }
                    
                    CompletableFuture.allOf(futures).get(60, TimeUnit.SECONDS);
                    
                    totalProcessed = processedCount.get();
                    assertEquals(testSize, totalProcessed);
                    testSuccess = true;
                    
                } finally {
                    executor.shutdown();
                    executor.awaitTermination(60, TimeUnit.SECONDS);
                }
                
            } catch (Exception e) {
                log.error("❌ Scalability test failed for size {}", testSize, e);
                throw e;
            } finally {
                long duration = Duration.between(startTime, Instant.now()).toMillis();
                double throughput = (double) totalProcessed / (duration / 1000.0);
                
                reportGenerator.addTestResult(
                    String.format("Scalability_Test_%dK", testSize / 1000),
                    testSuccess,
                    duration,
                    totalProcessed,
                    throughput,
                    String.format("Processing %d notes with simulated 1ms delay", testSize)
                );
                
                log.info("📊 Size {} completed: {} notes in {} ms ({:.2f} notes/sec)", 
                    testSize, totalProcessed, duration, throughput);
            }
        }
    }

    @Test
    public void testMemoryEfficiencyCheck() throws Exception {
        log.info("🧠 Starting Memory Efficiency Check");
        
        Instant startTime = Instant.now();
        boolean testSuccess = false;
        int totalProcessed = 0;
        
        try {
            Runtime runtime = Runtime.getRuntime();
            long initialMemory = runtime.totalMemory() - runtime.freeMemory();
            
            int iterations = 20;
            int notesPerIteration = 5000;
            totalProcessed = iterations * notesPerIteration;
            
            log.info("🎯 Target: {} iterations × {} notes = {} total notes", 
                iterations, notesPerIteration, totalProcessed);
            log.info("💾 Initial memory: {:.2f} MB", initialMemory / 1024.0 / 1024.0);
            
            for (int i = 0; i < iterations; i++) {
                // Generate notes for this iteration
                for (int j = 0; j < notesPerIteration; j++) {
                    String note = testDataGenerator.generateRealisticNoteJson();
                    assertNotNull(note);
                    // Immediately nullify to help GC
                    note = null;
                }
                
                // Force GC every 5 iterations
                if (i % 5 == 0) {
                    System.gc();
                    Thread.sleep(10);
                    
                    long currentMemory = runtime.totalMemory() - runtime.freeMemory();
                    log.info("📈 Iteration {}/{}: Generated {} notes, Memory: {:.2f} MB", 
                        i + 1, iterations, (i + 1) * notesPerIteration, 
                        currentMemory / 1024.0 / 1024.0);
                }
            }
            
            // Final memory check
            System.gc();
            Thread.sleep(100);
            long finalMemory = runtime.totalMemory() - runtime.freeMemory();
            long memoryIncrease = finalMemory - initialMemory;
            
            log.info("💾 Final memory: {:.2f} MB (increase: {:.2f} MB)", 
                finalMemory / 1024.0 / 1024.0, memoryIncrease / 1024.0 / 1024.0);
            
            // Memory efficiency assertion
            assertTrue(memoryIncrease <= 50 * 1024 * 1024, 
                "Memory increase should be <= 50MB, but was " + (memoryIncrease / 1024 / 1024) + "MB");
            
            testSuccess = true;
            
        } catch (Exception e) {
            log.error("❌ Memory efficiency test failed", e);
            throw e;
        } finally {
            long duration = Duration.between(startTime, Instant.now()).toMillis();
            double throughput = (double) totalProcessed / (duration / 1000.0);
            
            reportGenerator.addTestResult(
                "Memory_Efficiency_Check",
                testSuccess,
                duration,
                totalProcessed,
                throughput,
                String.format("%d iterations with memory monitoring and GC", totalProcessed / 5000)
            );
            
            log.info("📊 Memory test completed: {} notes in {} ms ({:.2f} notes/sec)", 
                totalProcessed, duration, throughput);
        }
    }
}