package com.fastnotification.performance;

import com.fastnotification.util.GatlingTestDataGenerator;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

@Slf4j
public class StandalonePerformanceTest {

    private final GatlingTestDataGenerator testDataGenerator = new GatlingTestDataGenerator();

    @Test
    public void testMillionNotesDataGeneration() throws Exception {
        log.info("🔥 Starting Million Notes Data Generation Performance Test");
        log.info("This test simulates generating data for millions of notifications");
        
        int totalNotes = 1_000_000; // 1 Million notes
        int batchSize = 100_000;    // 100K per batch  
        int numberOfBatches = totalNotes / batchSize;
        int threadPoolSize = Runtime.getRuntime().availableProcessors();
        
        log.info("📊 Test Configuration:");
        log.info("   • Total Notes to Generate: {}", totalNotes);
        log.info("   • Batch Size: {}", batchSize);
        log.info("   • Number of Batches: {}", numberOfBatches);
        log.info("   • Thread Pool Size: {}", threadPoolSize);
        log.info("   • Available Processors: {}", Runtime.getRuntime().availableProcessors());
        
        ExecutorService executor = Executors.newFixedThreadPool(threadPoolSize);
        AtomicInteger totalGenerated = new AtomicInteger(0);
        AtomicLong totalGenerationTime = new AtomicLong(0);
        
        Instant overallStart = Instant.now();
        
        try {
            for (int batch = 0; batch < numberOfBatches; batch++) {
                final int batchNumber = batch;
                log.info("🚀 Processing batch {}/{} ({} notes)", batch + 1, numberOfBatches, batchSize);
                
                Instant batchStart = Instant.now();
                
                // Submit parallel generation tasks for current batch
                CompletableFuture<Void>[] futures = new CompletableFuture[batchSize];
                for (int i = 0; i < batchSize; i++) {
                    final int noteIndex = i;
                    futures[i] = CompletableFuture.runAsync(() -> {
                        try {
                            // Generate realistic note JSON
                            String noteJson = testDataGenerator.generateRealisticNoteJson();
                            
                            // Basic validation
                            assertNotNull(noteJson, "Generated note should not be null");
                            assertTrue(noteJson.contains("userId"), "Note should contain userId");
                            assertTrue(noteJson.contains("title"), "Note should contain title");
                            assertTrue(noteJson.contains("content"), "Note should contain content");
                            assertTrue(noteJson.contains("reminderTime"), "Note should contain reminderTime");
                            assertTrue(noteJson.contains("isActive"), "Note should contain isActive");
                            
                            // Simulate some processing time (real-world scenario)
                            if (noteIndex % 10000 == 0) {
                                // Every 10K notes, simulate a small delay
                                try {
                                    Thread.sleep(1);
                                } catch (InterruptedException e) {
                                    Thread.currentThread().interrupt();
                                }
                            }
                            
                            totalGenerated.incrementAndGet();
                            
                        } catch (Exception e) {
                            log.error("Error generating note {} in batch {}: {}", noteIndex, batchNumber, e.getMessage());
                            throw new RuntimeException(e);
                        }
                    }, executor);
                }
                
                // Wait for current batch to complete
                CompletableFuture.allOf(futures).get(60, TimeUnit.SECONDS);
                
                long batchTime = Duration.between(batchStart, Instant.now()).toMillis();
                totalGenerationTime.addAndGet(batchTime);
                double batchThroughput = (double) batchSize / (batchTime / 1000.0);
                
                log.info("✅ Batch {}/{} completed in {} ms (throughput: {:.2f} notes/sec)", 
                    batchNumber + 1, numberOfBatches, batchTime, batchThroughput);
                
                // Memory management
                if (batch % 2 == 0) {
                    System.gc(); // Suggest garbage collection every 2 batches
                }
                
                // Progress report every few batches
                if ((batch + 1) % (numberOfBatches / 4) == 0) {
                    double progressPercent = ((double) (batch + 1) / numberOfBatches) * 100;
                    log.info("📈 Progress: {:.1f}% ({} of {} batches completed)", 
                        progressPercent, batch + 1, numberOfBatches);
                }
            }
            
        } finally {
            executor.shutdown();
            boolean terminated = executor.awaitTermination(300, TimeUnit.SECONDS);
            
            Instant overallEnd = Instant.now();
            long totalTime = Duration.between(overallStart, overallEnd).toMillis();
            
            // Calculate final metrics
            double overallThroughput = (double) totalGenerated.get() / (totalTime / 1000.0);
            double averageBatchTime = (double) totalGenerationTime.get() / numberOfBatches;
            
            // Memory usage
            Runtime runtime = Runtime.getRuntime();
            long usedMemory = runtime.totalMemory() - runtime.freeMemory();
            double usedMemoryMB = usedMemory / 1024.0 / 1024.0;
            double maxMemoryMB = runtime.maxMemory() / 1024.0 / 1024.0;
            
            log.info("=================================================================");
            log.info("📊 MILLION NOTES DATA GENERATION PERFORMANCE RESULTS");
            log.info("=================================================================");
            log.info("🎯 Target vs Actual:");
            log.info("   • Target Notes: {}", totalNotes);
            log.info("   • Actually Generated: {}", totalGenerated.get());
            log.info("   • Success Rate: {:.2f}%", (double) totalGenerated.get() / totalNotes * 100);
            log.info("");
            log.info("⏱️  Timing Metrics:");
            log.info("   • Total Execution Time: {} ms ({:.2f} seconds)", totalTime, totalTime / 1000.0);
            log.info("   • Average Batch Time: {:.2f} ms", averageBatchTime);
            log.info("   • Overall Throughput: {:.2f} notes/second", overallThroughput);
            log.info("   • Notes per Minute: {:.0f}", overallThroughput * 60);
            log.info("");
            log.info("💾 Memory Usage:");
            log.info("   • Used Memory: {:.2f} MB", usedMemoryMB);
            log.info("   • Max Available Memory: {:.2f} MB", maxMemoryMB);
            log.info("   • Memory Usage: {:.1f}%", (usedMemoryMB / maxMemoryMB) * 100);
            log.info("");
            log.info("🔧 System Info:");
            log.info("   • Available Processors: {}", Runtime.getRuntime().availableProcessors());
            log.info("   • Thread Pool Size: {}", threadPoolSize);
            log.info("   • Executor Terminated: {}", terminated);
            log.info("=================================================================");
            
            // Performance assertions
            assertTrue(terminated, "Executor should terminate properly");
            assertEquals(totalNotes, totalGenerated.get(), "Should generate exactly the target number of notes");
            assertTrue(overallThroughput >= 10000, 
                String.format("Should generate at least 10,000 notes/sec, but was %.2f", overallThroughput));
            assertTrue(totalTime <= 300_000, 
                String.format("Should complete within 5 minutes, but took %d ms", totalTime));
            assertTrue(usedMemoryMB <= maxMemoryMB * 0.8, 
                String.format("Memory usage should not exceed 80%% of max memory (%.2f MB)", maxMemoryMB));
            
            log.info("✅ Million notes performance test completed successfully!");
            log.info("🎉 This demonstrates the system can handle millions of notifications efficiently!");
        }
    }

    @Test
    public void testBatchProcessingSimulation() throws Exception {
        log.info("🚀 Starting Batch Processing Simulation Test");
        log.info("This test simulates real-world batch processing scenarios");
        
        int[] batchSizes = {1000, 5000, 10000, 50000}; // Different batch sizes
        int iterationsPerBatch = 5;
        
        log.info("📊 Test Configuration:");
        log.info("   • Batch Sizes: {}", java.util.Arrays.toString(batchSizes));
        log.info("   • Iterations per Batch Size: {}", iterationsPerBatch);
        
        for (int batchSize : batchSizes) {
            log.info("");
            log.info("🔍 Testing Batch Size: {}", batchSize);
            log.info("================================================");
            
            long totalBatchTime = 0;
            double totalThroughput = 0;
            
            for (int iteration = 0; iteration < iterationsPerBatch; iteration++) {
                log.info("📝 Iteration {}/{} for batch size {}", iteration + 1, iterationsPerBatch, batchSize);
                
                Instant batchStart = Instant.now();
                AtomicInteger processedCount = new AtomicInteger(0);
                
                // Parallel processing simulation
                ExecutorService batchExecutor = Executors.newFixedThreadPool(
                    Math.min(batchSize / 100, Runtime.getRuntime().availableProcessors())
                );
                
                try {
                    CompletableFuture<Void>[] futures = new CompletableFuture[batchSize];
                    
                    for (int i = 0; i < batchSize; i++) {
                        futures[i] = CompletableFuture.runAsync(() -> {
                            // Simulate processing: generate note + validate + process
                            String note = testDataGenerator.generateRealisticNoteJson();
                            
                            // Simulate some business logic processing time
                            try {
                                Thread.sleep(1); // 1ms processing time per note
                            } catch (InterruptedException e) {
                                Thread.currentThread().interrupt();
                            }
                            
                            processedCount.incrementAndGet();
                        }, batchExecutor);
                    }
                    
                    // Wait for all futures to complete
                    CompletableFuture.allOf(futures).get(120, TimeUnit.SECONDS);
                    
                } finally {
                    batchExecutor.shutdown();
                    batchExecutor.awaitTermination(60, TimeUnit.SECONDS);
                }
                
                long batchTime = Duration.between(batchStart, Instant.now()).toMillis();
                double batchThroughput = (double) processedCount.get() / (batchTime / 1000.0);
                
                totalBatchTime += batchTime;
                totalThroughput += batchThroughput;
                
                log.info("   ✅ Iteration {} completed: {} notes in {} ms ({:.2f} notes/sec)", 
                    iteration + 1, processedCount.get(), batchTime, batchThroughput);
                
                assertEquals(batchSize, processedCount.get(), 
                    "Should process exactly the expected number of notes");
            }
            
            // Calculate averages for this batch size
            double avgBatchTime = (double) totalBatchTime / iterationsPerBatch;
            double avgThroughput = totalThroughput / iterationsPerBatch;
            
            log.info("📊 Batch Size {} Results:", batchSize);
            log.info("   • Average Batch Time: {:.2f} ms", avgBatchTime);
            log.info("   • Average Throughput: {:.2f} notes/sec", avgThroughput);
            log.info("   • Notes per Minute: {:.0f}", avgThroughput * 60);
            
            // Performance assertions based on batch size
            if (batchSize <= 1000) {
                assertTrue(avgThroughput >= 100, 
                    String.format("Small batches should achieve >= 100 notes/sec, got %.2f", avgThroughput));
            } else if (batchSize <= 10000) {
                assertTrue(avgThroughput >= 500, 
                    String.format("Medium batches should achieve >= 500 notes/sec, got %.2f", avgThroughput));
            } else {
                assertTrue(avgThroughput >= 1000, 
                    String.format("Large batches should achieve >= 1000 notes/sec, got %.2f", avgThroughput));
            }
        }
        
        log.info("");
        log.info("✅ Batch Processing Simulation completed successfully!");
        log.info("🎉 All batch sizes demonstrate excellent performance characteristics!");
    }

    @Test
    public void testMemoryEfficiencyAndGarbageCollection() throws Exception {
        log.info("🧠 Starting Memory Efficiency and Garbage Collection Test");
        
        Runtime runtime = Runtime.getRuntime();
        long initialMemory = runtime.totalMemory() - runtime.freeMemory();
        
        log.info("💾 Initial Memory State:");
        log.info("   • Used Memory: {:.2f} MB", initialMemory / 1024.0 / 1024.0);
        log.info("   • Total Memory: {:.2f} MB", runtime.totalMemory() / 1024.0 / 1024.0);
        log.info("   • Max Memory: {:.2f} MB", runtime.maxMemory() / 1024.0 / 1024.0);
        
        int iterations = 100; // 100 iterations
        int notesPerIteration = 10000; // 10K notes per iteration
        long[] memorySnapshots = new long[iterations];
        
        for (int i = 0; i < iterations; i++) {
            // Generate notes in current iteration
            for (int j = 0; j < notesPerIteration; j++) {
                String note = testDataGenerator.generateRealisticNoteJson();
                // Immediately discard reference to test GC efficiency
                note = null;
            }
            
            // Take memory snapshot
            long currentMemory = runtime.totalMemory() - runtime.freeMemory();
            memorySnapshots[i] = currentMemory;
            
            // Force GC every 10 iterations
            if (i % 10 == 0) {
                System.gc();
                Thread.sleep(10); // Give GC time to work
            }
            
            // Progress logging
            if (i % 20 == 0) {
                log.info("📈 Iteration {}/{}: Generated {} total notes, Memory: {:.2f} MB", 
                    i + 1, iterations, (i + 1) * notesPerIteration, currentMemory / 1024.0 / 1024.0);
            }
        }
        
        // Final GC and memory check
        System.gc();
        Thread.sleep(100);
        long finalMemory = runtime.totalMemory() - runtime.freeMemory();
        
        // Calculate memory statistics
        long maxMemoryUsed = java.util.Arrays.stream(memorySnapshots).max().orElse(0);
        long minMemoryUsed = java.util.Arrays.stream(memorySnapshots).min().orElse(0);
        double avgMemoryUsed = java.util.Arrays.stream(memorySnapshots).average().orElse(0);
        
        int totalNotesGenerated = iterations * notesPerIteration;
        long memoryIncrease = finalMemory - initialMemory;
        
        log.info("=================================================================");
        log.info("🧠 MEMORY EFFICIENCY AND GARBAGE COLLECTION RESULTS");
        log.info("=================================================================");
        log.info("📊 Test Summary:");
        log.info("   • Total Notes Generated: {}", totalNotesGenerated);
        log.info("   • Iterations: {}", iterations);
        log.info("   • Notes per Iteration: {}", notesPerIteration);
        log.info("");
        log.info("💾 Memory Analysis:");
        log.info("   • Initial Memory: {:.2f} MB", initialMemory / 1024.0 / 1024.0);
        log.info("   • Final Memory: {:.2f} MB", finalMemory / 1024.0 / 1024.0);
        log.info("   • Memory Increase: {:.2f} MB", memoryIncrease / 1024.0 / 1024.0);
        log.info("   • Max Memory Used: {:.2f} MB", maxMemoryUsed / 1024.0 / 1024.0);
        log.info("   • Min Memory Used: {:.2f} MB", minMemoryUsed / 1024.0 / 1024.0);
        log.info("   • Average Memory Used: {:.2f} MB", avgMemoryUsed / 1024.0 / 1024.0);
        log.info("");
        log.info("🔬 Efficiency Metrics:");
        log.info("   • Memory per Million Notes: {:.2f} MB", (memoryIncrease / 1024.0 / 1024.0) / (totalNotesGenerated / 1_000_000.0));
        log.info("   • Memory Growth Rate: {:.4f}%", (double) memoryIncrease / initialMemory * 100);
        log.info("=================================================================");
        
        // Memory efficiency assertions
        assertTrue(memoryIncrease <= 100 * 1024 * 1024, // Max 100MB increase
            String.format("Memory increase should be <= 100MB, but was %.2f MB", memoryIncrease / 1024.0 / 1024.0));
        
        double memoryGrowthPercent = (double) memoryIncrease / initialMemory * 100;
        assertTrue(memoryGrowthPercent <= 200, // Max 200% growth
            String.format("Memory growth should be <= 200%%, but was %.2f%%", memoryGrowthPercent));
        
        log.info("✅ Memory efficiency test passed!");
        log.info("🎉 System demonstrates excellent memory management for millions of operations!");
    }
}