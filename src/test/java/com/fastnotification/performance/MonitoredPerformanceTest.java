package com.fastnotification.performance;

import com.fastnotification.monitoring.PerformanceMonitor;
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
public class MonitoredPerformanceTest {

    private static PerformanceMonitor monitor;
    private final GatlingTestDataGenerator testDataGenerator = new GatlingTestDataGenerator();

    @BeforeAll
    static void setupMonitoring() {
        monitor = new PerformanceMonitor();
        log.info("🔍 Performance monitoring initialized");
    }

    @AfterAll
    static void generateReports() {
        if (monitor != null) {
            monitor.generateReports();
            log.info("📊 Performance reports generated successfully!");
            log.info("📁 Check target/performance-reports/ directory for detailed reports");
        }
    }

    @Test
    public void testMonitoredMillionNotesGeneration() throws Exception {
        String testName = "Million_Notes_Generation_Test";
        PerformanceMonitor.TestMetrics metrics = monitor.startTest(testName);
        
        log.info("🚀 Starting monitored million notes generation test");
        
        boolean testSuccess = false;
        try {
            int totalNotes = 1_000_000;
            int batchSize = 100_000;
            int numberOfBatches = totalNotes / batchSize;
            int threadPoolSize = Runtime.getRuntime().availableProcessors();
            
            ExecutorService executor = Executors.newFixedThreadPool(threadPoolSize);
            AtomicInteger totalGenerated = new AtomicInteger(0);
            
            log.info("📊 Test Configuration: {} notes in {} batches of {}", 
                totalNotes, numberOfBatches, batchSize);
            
            try {
                for (int batch = 0; batch < numberOfBatches; batch++) {
                    final int batchNumber = batch;
                    
                    // Memory snapshot before batch
                    Runtime runtime = Runtime.getRuntime();
                    long usedMemory = runtime.totalMemory() - runtime.freeMemory();
                    monitor.recordMemorySnapshot(testName, 
                        usedMemory / 1024 / 1024, 
                        runtime.totalMemory() / 1024 / 1024, 
                        runtime.maxMemory() / 1024 / 1024);
                    
                    Instant batchStart = Instant.now();
                    
                    // Generate notes for current batch
                    CompletableFuture<Void>[] futures = new CompletableFuture[batchSize];
                    for (int i = 0; i < batchSize; i++) {
                        futures[i] = CompletableFuture.runAsync(() -> {
                            String noteJson = testDataGenerator.generateRealisticNoteJson();
                            assertNotNull(noteJson);
                            totalGenerated.incrementAndGet();
                        }, executor);
                    }
                    
                    // Wait for batch completion
                    CompletableFuture.allOf(futures).get(60, TimeUnit.SECONDS);
                    
                    long batchDuration = Duration.between(batchStart, Instant.now()).toMillis();
                    
                    // Record batch result
                    monitor.recordBatchResult(testName, batchSize, batchDuration, batchSize);
                    
                    log.info("✅ Batch {}/{} completed: {} notes in {} ms", 
                        batchNumber + 1, numberOfBatches, batchSize, batchDuration);
                    
                    // Progress monitoring
                    if ((batch + 1) % (numberOfBatches / 4) == 0) {
                        double progress = ((double)(batch + 1) / numberOfBatches) * 100;
                        log.info("📈 Progress: {:.1f}% - Generated {} notes so far", 
                            progress, totalGenerated.get());
                    }
                }
                
                assertEquals(totalNotes, totalGenerated.get());
                testSuccess = true;
                
            } finally {
                executor.shutdown();
                executor.awaitTermination(60, TimeUnit.SECONDS);
            }
            
            log.info("🎉 Million notes test completed successfully: {} notes generated", 
                totalGenerated.get());
                
        } catch (Exception e) {
            log.error("❌ Test failed", e);
            throw e;
        } finally {
            monitor.finishTest(testName, testSuccess);
        }
    }

    @Test 
    public void testMonitoredBatchPerformanceComparison() throws Exception {
        String testName = "Batch_Performance_Comparison_Test";
        monitor.startTest(testName);
        
        log.info("🔍 Starting monitored batch performance comparison test");
        
        boolean testSuccess = false;
        try {
            int[] batchSizes = {1000, 5000, 10000, 25000};
            int iterationsPerSize = 3;
            
            for (int batchSize : batchSizes) {
                log.info("🧪 Testing batch size: {}", batchSize);
                
                for (int iteration = 0; iteration < iterationsPerSize; iteration++) {
                    // Memory snapshot
                    Runtime runtime = Runtime.getRuntime();
                    long usedMemory = runtime.totalMemory() - runtime.freeMemory();
                    monitor.recordMemorySnapshot(testName, 
                        usedMemory / 1024 / 1024, 
                        runtime.totalMemory() / 1024 / 1024, 
                        runtime.maxMemory() / 1024 / 1024);
                    
                    Instant batchStart = Instant.now();
                    AtomicInteger processedCount = new AtomicInteger(0);
                    
                    // Process batch
                    ExecutorService batchExecutor = Executors.newFixedThreadPool(
                        Math.min(batchSize / 100, Runtime.getRuntime().availableProcessors())
                    );
                    
                    try {
                        CompletableFuture<Void>[] futures = new CompletableFuture[batchSize];
                        
                        for (int i = 0; i < batchSize; i++) {
                            futures[i] = CompletableFuture.runAsync(() -> {
                                String note = testDataGenerator.generateRealisticNoteJson();
                                assertNotNull(note);
                                
                                // Simulate processing delay
                                try {
                                    Thread.sleep(1);
                                } catch (InterruptedException e) {
                                    Thread.currentThread().interrupt();
                                }
                                
                                processedCount.incrementAndGet();
                            }, batchExecutor);
                        }
                        
                        CompletableFuture.allOf(futures).get(120, TimeUnit.SECONDS);
                        
                    } finally {
                        batchExecutor.shutdown();
                        batchExecutor.awaitTermination(60, TimeUnit.SECONDS);
                    }
                    
                    long batchDuration = Duration.between(batchStart, Instant.now()).toMillis();
                    
                    // Record result
                    monitor.recordBatchResult(testName, batchSize, batchDuration, processedCount.get());
                    
                    double throughput = (double) processedCount.get() / (batchDuration / 1000.0);
                    log.info("📊 Batch {} (iteration {}): {} items in {} ms ({:.2f} items/sec)", 
                        batchSize, iteration + 1, processedCount.get(), batchDuration, throughput);
                    
                    assertEquals(batchSize, processedCount.get());
                }
            }
            
            testSuccess = true;
            log.info("✅ Batch performance comparison completed successfully");
            
        } catch (Exception e) {
            log.error("❌ Batch performance test failed", e);
            throw e;
        } finally {
            monitor.finishTest(testName, testSuccess);
        }
    }

    @Test
    public void testMonitoredMemoryUsagePattern() throws Exception {
        String testName = "Memory_Usage_Pattern_Test";
        monitor.startTest(testName);
        
        log.info("🧠 Starting monitored memory usage pattern test");
        
        boolean testSuccess = false;
        try {
            int totalIterations = 50;
            int notesPerIteration = 20000;
            
            for (int i = 0; i < totalIterations; i++) {
                // Take memory snapshot before each iteration
                Runtime runtime = Runtime.getRuntime();
                long usedMemory = runtime.totalMemory() - runtime.freeMemory();
                monitor.recordMemorySnapshot(testName, 
                    usedMemory / 1024 / 1024, 
                    runtime.totalMemory() / 1024 / 1024, 
                    runtime.maxMemory() / 1024 / 1024);
                
                Instant iterationStart = Instant.now();
                
                // Generate notes for this iteration
                for (int j = 0; j < notesPerIteration; j++) {
                    String note = testDataGenerator.generateRealisticNoteJson();
                    assertNotNull(note);
                    // Immediately nullify to help GC
                    note = null;
                }
                
                long iterationDuration = Duration.between(iterationStart, Instant.now()).toMillis();
                
                // Record iteration as a batch
                monitor.recordBatchResult(testName, notesPerIteration, iterationDuration, notesPerIteration);
                
                // Periodic logging
                if (i % 10 == 0) {
                    log.info("📈 Memory iteration {}/{}: Generated {} notes, Memory: {:.2f} MB", 
                        i + 1, totalIterations, (i + 1) * notesPerIteration, 
                        usedMemory / 1024.0 / 1024.0);
                }
                
                // Force GC every 10 iterations
                if (i % 10 == 0) {
                    System.gc();
                    Thread.sleep(10);
                }
            }
            
            // Final memory snapshot
            Runtime runtime = Runtime.getRuntime();
            System.gc();
            Thread.sleep(100);
            long finalUsedMemory = runtime.totalMemory() - runtime.freeMemory();
            monitor.recordMemorySnapshot(testName, 
                finalUsedMemory / 1024 / 1024, 
                runtime.totalMemory() / 1024 / 1024, 
                runtime.maxMemory() / 1024 / 1024);
            
            testSuccess = true;
            log.info("✅ Memory usage pattern test completed: {} total notes generated", 
                totalIterations * notesPerIteration);
                
        } catch (Exception e) {
            log.error("❌ Memory usage test failed", e);
            throw e;
        } finally {
            monitor.finishTest(testName, testSuccess);
        }
    }
}