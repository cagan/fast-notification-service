package com.fastnotification.util;

import com.github.javafaker.Faker;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;

@Component
@Slf4j
public class GatlingTestDataGenerator {

    private final Faker faker = new Faker();
    private final Random random = new Random();
    private final String[] userIds = {"user1", "user2", "user3", "user4", "user5", "user6", "user7", "user8", "user9", "user10"};
    
    public String generateRandomNoteJson() {
        String userId = userIds[random.nextInt(userIds.length)];
        String title = faker.lorem().sentence(3);
        String content = faker.lorem().paragraph();
        long reminderTime = LocalDateTime.now().plusHours(random.nextInt(24)).toEpochSecond(ZoneOffset.UTC) * 1000;
        
        return String.format("""
            {
                "userId": "%s",
                "title": "%s",
                "content": "%s",
                "reminderTime": %d,
                "isActive": true
            }""", userId, title, content, reminderTime);
    }
    
    public List<String> generateBatchNoteJsons(int count) {
        log.info("Generating {} test notes", count);
        
        List<String> notes = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            notes.add(generateRandomNoteJson());
        }
        
        log.info("Generated {} test notes successfully", count);
        return notes;
    }
    
    public CompletableFuture<List<String>> generateBatchNoteJsonsAsync(int count) {
        log.info("Generating {} test notes asynchronously", count);
        
        return CompletableFuture.supplyAsync(() -> {
            List<String> notes = new ArrayList<>();
            IntStream.range(0, count)
                .parallel()
                .forEach(i -> {
                    synchronized (notes) {
                        notes.add(generateRandomNoteJson());
                    }
                });
            
            log.info("Generated {} test notes asynchronously", count);
            return notes;
        });
    }
    
    public List<String> generateMillionNotes() {
        log.info("Starting to generate 1 million notes for performance testing");
        
        int batchSize = 100_000;
        int totalBatches = 10;
        List<String> allNotes = new ArrayList<>();
        
        ExecutorService executor = Executors.newFixedThreadPool(
            Runtime.getRuntime().availableProcessors()
        );
        
        try {
            List<CompletableFuture<List<String>>> futures = new ArrayList<>();
            
            for (int batch = 0; batch < totalBatches; batch++) {
                final int batchNumber = batch;
                CompletableFuture<List<String>> future = CompletableFuture.supplyAsync(() -> {
                    log.info("Processing batch {}/{}", batchNumber + 1, totalBatches);
                    return generateBatchNoteJsons(batchSize);
                }, executor);
                
                futures.add(future);
            }
            
            for (CompletableFuture<List<String>> future : futures) {
                allNotes.addAll(future.get());
            }
            
            log.info("Successfully generated {} notes total", allNotes.size());
            return allNotes;
            
        } catch (Exception e) {
            log.error("Error generating million notes", e);
            throw new RuntimeException("Failed to generate test data", e);
        } finally {
            executor.shutdown();
        }
    }
    
    public String generateRandomUserId() {
        return userIds[random.nextInt(userIds.length)];
    }
    
    public String generateRealisticNoteJson() {
        String userId = generateRandomUserId();
        String title = faker.options().option(
            "Meeting with " + faker.name().firstName(),
            "Call " + faker.company().name(),
            "Doctor appointment",
            "Birthday: " + faker.name().firstName(),
            "Pay " + faker.company().name() + " bill",
            "Buy " + faker.commerce().productName()
        );
        
        String content = faker.options().option(
            "Don't forget this important meeting at " + faker.address().streetAddress(),
            "Call back regarding " + faker.commerce().productName(),
            "Annual checkup at " + faker.address().city(),
            "Birthday celebration at " + faker.address().streetAddress(),
            "Payment due for " + faker.commerce().productName(),
            "Shopping reminder for " + faker.commerce().productName()
        );
        
        long reminderTime = LocalDateTime.now()
            .plusDays(random.nextInt(30))
            .plusHours(random.nextInt(24))
            .toEpochSecond(ZoneOffset.UTC) * 1000;
        
        return String.format("""
            {
                "userId": "%s",
                "title": "%s",
                "content": "%s",
                "reminderTime": %d,
                "isActive": true
            }""", userId, title, content, reminderTime);
    }
}