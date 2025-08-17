package com.fastnotification.monitoring;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;

import java.io.File;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@Slf4j
public class PerformanceMonitor {
    
    private static final String REPORTS_DIR = "target/performance-reports";
    private static final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .enable(SerializationFeature.INDENT_OUTPUT);
    
    private final ConcurrentHashMap<String, TestMetrics> testMetrics = new ConcurrentHashMap<>();
    private final String reportId;
    
    public PerformanceMonitor() {
        this.reportId = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
        createReportsDirectory();
    }
    
    public TestMetrics startTest(String testName) {
        TestMetrics metrics = new TestMetrics(testName);
        testMetrics.put(testName, metrics);
        log.info("🔍 Started monitoring test: {}", testName);
        return metrics;
    }
    
    public void recordBatchResult(String testName, int batchSize, long durationMs, int processedCount) {
        TestMetrics metrics = testMetrics.get(testName);
        if (metrics != null) {
            BatchResult batch = new BatchResult();
            batch.batchSize = batchSize;
            batch.durationMs = durationMs;
            batch.processedCount = processedCount;
            batch.throughput = (double) processedCount / (durationMs / 1000.0);
            batch.timestamp = LocalDateTime.now();
            
            metrics.addBatchResult(batch);
        }
    }
    
    public void recordMemorySnapshot(String testName, long usedMemoryMB, long totalMemoryMB, long maxMemoryMB) {
        TestMetrics metrics = testMetrics.get(testName);
        if (metrics != null) {
            MemorySnapshot snapshot = new MemorySnapshot();
            snapshot.usedMemoryMB = usedMemoryMB;
            snapshot.totalMemoryMB = totalMemoryMB;
            snapshot.maxMemoryMB = maxMemoryMB;
            snapshot.timestamp = LocalDateTime.now();
            
            metrics.addMemorySnapshot(snapshot);
        }
    }
    
    public void finishTest(String testName, boolean success) {
        TestMetrics metrics = testMetrics.get(testName);
        if (metrics != null) {
            metrics.endTest(success);
            log.info("✅ Finished monitoring test: {} - Status: {}", testName, success ? "SUCCESS" : "FAILED");
        }
    }
    
    public void generateReports() {
        try {
            generateJsonReport();
            generateHtmlReport();
            generateCsvReport();
            log.info("📊 Performance reports generated in: {}", REPORTS_DIR);
        } catch (IOException e) {
            log.error("Failed to generate performance reports", e);
        }
    }
    
    private void generateJsonReport() throws IOException {
        PerformanceReport report = new PerformanceReport();
        report.reportId = reportId;
        report.generatedAt = LocalDateTime.now();
        report.testResults = new ArrayList<>(testMetrics.values());
        
        File jsonFile = new File(REPORTS_DIR, String.format("performance_report_%s.json", reportId));
        objectMapper.writeValue(jsonFile, report);
    }
    
    private void generateHtmlReport() throws IOException {
        StringBuilder html = new StringBuilder();
        html.append("<!DOCTYPE html>\n<html>\n<head>\n");
        html.append("<title>Performance Test Report - ").append(reportId).append("</title>\n");
        html.append("<style>\n");
        html.append("body { font-family: Arial, sans-serif; margin: 20px; }\n");
        html.append("table { border-collapse: collapse; width: 100%; margin: 20px 0; }\n");
        html.append("th, td { border: 1px solid #ddd; padding: 8px; text-align: left; }\n");
        html.append("th { background-color: #f2f2f2; }\n");
        html.append(".metric { background-color: #e7f3ff; }\n");
        html.append(".success { color: green; font-weight: bold; }\n");
        html.append(".failed { color: red; font-weight: bold; }\n");
        html.append("</style>\n");
        html.append("</head>\n<body>\n");
        
        html.append("<h1>🚀 Performance Test Report</h1>\n");
        html.append("<p><strong>Report ID:</strong> ").append(reportId).append("</p>\n");
        html.append("<p><strong>Generated At:</strong> ").append(LocalDateTime.now()).append("</p>\n");
        
        for (TestMetrics metrics : testMetrics.values()) {
            html.append("<h2>📊 ").append(metrics.testName).append("</h2>\n");
            html.append("<table>\n");
            html.append("<tr><th>Metric</th><th>Value</th></tr>\n");
            html.append("<tr><td>Status</td><td class=\"").append(metrics.success ? "success" : "failed").append("\">")
                .append(metrics.success ? "SUCCESS" : "FAILED").append("</td></tr>\n");
            html.append("<tr><td>Duration</td><td>").append(metrics.getDurationMs()).append(" ms</td></tr>\n");
            html.append("<tr><td>Total Processed</td><td>").append(metrics.getTotalProcessed()).append("</td></tr>\n");
            html.append("<tr><td>Average Throughput</td><td>").append(String.format("%.2f", metrics.getAverageThroughput())).append(" items/sec</td></tr>\n");
            html.append("<tr><td>Batches</td><td>").append(metrics.batchResults.size()).append("</td></tr>\n");
            html.append("</table>\n");
            
            if (!metrics.batchResults.isEmpty()) {
                html.append("<h3>Batch Results</h3>\n");
                html.append("<table>\n");
                html.append("<tr><th>Batch</th><th>Size</th><th>Duration (ms)</th><th>Processed</th><th>Throughput (items/sec)</th></tr>\n");
                for (int i = 0; i < metrics.batchResults.size(); i++) {
                    BatchResult batch = metrics.batchResults.get(i);
                    html.append("<tr><td>").append(i + 1).append("</td>");
                    html.append("<td>").append(batch.batchSize).append("</td>");
                    html.append("<td>").append(batch.durationMs).append("</td>");
                    html.append("<td>").append(batch.processedCount).append("</td>");
                    html.append("<td>").append(String.format("%.2f", batch.throughput)).append("</td></tr>\n");
                }
                html.append("</table>\n");
            }
        }
        
        html.append("</body>\n</html>");
        
        File htmlFile = new File(REPORTS_DIR, String.format("performance_report_%s.html", reportId));
        java.nio.file.Files.write(htmlFile.toPath(), html.toString().getBytes());
    }
    
    private void generateCsvReport() throws IOException {
        StringBuilder csv = new StringBuilder();
        csv.append("Test Name,Status,Duration (ms),Total Processed,Average Throughput (items/sec),Batches\n");
        
        for (TestMetrics metrics : testMetrics.values()) {
            csv.append(metrics.testName).append(",");
            csv.append(metrics.success ? "SUCCESS" : "FAILED").append(",");
            csv.append(metrics.getDurationMs()).append(",");
            csv.append(metrics.getTotalProcessed()).append(",");
            csv.append(String.format("%.2f", metrics.getAverageThroughput())).append(",");
            csv.append(metrics.batchResults.size()).append("\n");
        }
        
        File csvFile = new File(REPORTS_DIR, String.format("performance_summary_%s.csv", reportId));
        java.nio.file.Files.write(csvFile.toPath(), csv.toString().getBytes());
    }
    
    private void createReportsDirectory() {
        File dir = new File(REPORTS_DIR);
        if (!dir.exists()) {
            dir.mkdirs();
        }
    }
    
    @Data
    public static class TestMetrics {
        private String testName;
        private LocalDateTime startTime;
        private LocalDateTime endTime;
        private boolean success;
        private List<BatchResult> batchResults = new ArrayList<>();
        private List<MemorySnapshot> memorySnapshots = new ArrayList<>();
        private AtomicLong totalProcessed = new AtomicLong(0);
        
        public TestMetrics(String testName) {
            this.testName = testName;
            this.startTime = LocalDateTime.now();
        }
        
        public void addBatchResult(BatchResult batch) {
            batchResults.add(batch);
            totalProcessed.addAndGet(batch.processedCount);
        }
        
        public void addMemorySnapshot(MemorySnapshot snapshot) {
            memorySnapshots.add(snapshot);
        }
        
        public void endTest(boolean success) {
            this.endTime = LocalDateTime.now();
            this.success = success;
        }
        
        public long getDurationMs() {
            if (endTime == null) return 0;
            return java.time.Duration.between(startTime, endTime).toMillis();
        }
        
        public long getTotalProcessed() {
            return totalProcessed.get();
        }
        
        public double getAverageThroughput() {
            if (batchResults.isEmpty()) return 0;
            return batchResults.stream().mapToDouble(b -> b.throughput).average().orElse(0);
        }
    }
    
    @Data
    public static class BatchResult {
        private int batchSize;
        private long durationMs;
        private int processedCount;
        private double throughput;
        private LocalDateTime timestamp;
    }
    
    @Data
    public static class MemorySnapshot {
        private long usedMemoryMB;
        private long totalMemoryMB;
        private long maxMemoryMB;
        private LocalDateTime timestamp;
    }
    
    @Data
    public static class PerformanceReport {
        private String reportId;
        private LocalDateTime generatedAt;
        private List<TestMetrics> testResults;
    }
}