package com.fastnotification.monitoring;

import lombok.extern.slf4j.Slf4j;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

@Slf4j
public class SimpleReportGenerator {
    
    private static final String REPORTS_DIR = "target/performance-reports";
    private final List<TestResult> results = new ArrayList<>();
    private final String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
    
    public void addTestResult(String testName, boolean success, long durationMs, 
                             long totalProcessed, double avgThroughput, String details) {
        TestResult result = new TestResult();
        result.testName = testName;
        result.success = success;
        result.durationMs = durationMs;
        result.totalProcessed = totalProcessed;
        result.avgThroughput = avgThroughput;
        result.details = details;
        result.timestamp = LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
        
        results.add(result);
        log.info("📊 Recorded test result: {} - {}", testName, success ? "SUCCESS" : "FAILED");
    }
    
    public void generateReports() {
        createReportsDirectory();
        try {
            generateHtmlReport();
            generateCsvReport();
            generateTextSummary();
            log.info("✅ Performance reports generated in: {}", REPORTS_DIR);
            log.info("📁 Open target/performance-reports/performance_report_{}.html", timestamp);
        } catch (IOException e) {
            log.error("❌ Failed to generate reports", e);
        }
    }
    
    private void generateHtmlReport() throws IOException {
        String fileName = String.format("performance_report_%s.html", timestamp);
        File htmlFile = new File(REPORTS_DIR, fileName);
        
        try (FileWriter writer = new FileWriter(htmlFile)) {
            writer.write("<!DOCTYPE html>\n<html>\n<head>\n");
            writer.write("<meta charset='UTF-8'>\n");
            writer.write("<title>Performance Test Report - " + timestamp + "</title>\n");
            writer.write("<style>\n");
            writer.write("body { font-family: Arial, sans-serif; margin: 20px; background-color: #f5f5f5; }\n");
            writer.write(".container { max-width: 1200px; margin: 0 auto; background: white; padding: 20px; border-radius: 8px; box-shadow: 0 2px 10px rgba(0,0,0,0.1); }\n");
            writer.write("h1 { color: #333; text-align: center; border-bottom: 3px solid #4CAF50; padding-bottom: 10px; }\n");
            writer.write("h2 { color: #555; border-bottom: 1px solid #ddd; padding-bottom: 5px; }\n");
            writer.write("table { border-collapse: collapse; width: 100%; margin: 20px 0; }\n");
            writer.write("th, td { border: 1px solid #ddd; padding: 12px; text-align: left; }\n");
            writer.write("th { background-color: #4CAF50; color: white; font-weight: bold; }\n");
            writer.write(".success { color: #4CAF50; font-weight: bold; }\n");
            writer.write(".failed { color: #f44336; font-weight: bold; }\n");
            writer.write(".metric { background-color: #e8f5e8; }\n");
            writer.write(".summary { background-color: #f9f9f9; padding: 15px; border-radius: 5px; margin: 20px 0; }\n");
            writer.write(".emoji { font-size: 1.2em; }\n");
            writer.write("</style>\n");
            writer.write("</head>\n<body>\n");
            
            writer.write("<div class='container'>\n");
            writer.write("<h1><span class='emoji'>🚀</span> Performance Test Report</h1>\n");
            writer.write("<div class='summary'>\n");
            writer.write("<p><strong>📅 Generated:</strong> " + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")) + "</p>\n");
            writer.write("<p><strong>🏷️ Report ID:</strong> " + timestamp + "</p>\n");
            writer.write("<p><strong>📊 Total Tests:</strong> " + results.size() + "</p>\n");
            
            long successCount = results.stream().mapToLong(r -> r.success ? 1 : 0).sum();
            writer.write("<p><strong>✅ Success Rate:</strong> " + (successCount * 100 / results.size()) + "% (" + successCount + "/" + results.size() + ")</p>\n");
            writer.write("</div>\n");
            
            writer.write("<h2><span class='emoji'>📋</span> Test Results Summary</h2>\n");
            writer.write("<table>\n");
            writer.write("<tr><th>Test Name</th><th>Status</th><th>Duration (ms)</th><th>Processed Items</th><th>Avg Throughput (items/sec)</th><th>Details</th></tr>\n");
            
            for (TestResult result : results) {
                writer.write("<tr>");
                writer.write("<td><strong>" + result.testName + "</strong></td>");
                writer.write("<td class='" + (result.success ? "success" : "failed") + "'>" + (result.success ? "✅ SUCCESS" : "❌ FAILED") + "</td>");
                writer.write("<td>" + String.format("%,d", result.durationMs) + "</td>");
                writer.write("<td>" + String.format("%,d", result.totalProcessed) + "</td>");
                writer.write("<td>" + String.format("%.2f", result.avgThroughput) + "</td>");
                writer.write("<td>" + (result.details != null ? result.details : "-") + "</td>");
                writer.write("</tr>\n");
            }
            
            writer.write("</table>\n");
            
            // Performance Metrics Summary
            writer.write("<h2><span class='emoji'>📈</span> Performance Metrics</h2>\n");
            writer.write("<table>\n");
            writer.write("<tr><th>Metric</th><th>Value</th></tr>\n");
            
            long totalProcessed = results.stream().mapToLong(r -> r.totalProcessed).sum();
            long totalDuration = results.stream().mapToLong(r -> r.durationMs).sum();
            double avgThroughput = results.stream().mapToDouble(r -> r.avgThroughput).average().orElse(0);
            
            writer.write("<tr class='metric'><td><strong>Total Items Processed</strong></td><td>" + String.format("%,d", totalProcessed) + "</td></tr>\n");
            writer.write("<tr class='metric'><td><strong>Total Test Duration</strong></td><td>" + String.format("%,d ms (%.2f seconds)", totalDuration, totalDuration / 1000.0) + "</td></tr>\n");
            writer.write("<tr class='metric'><td><strong>Average Throughput</strong></td><td>" + String.format("%.2f items/sec", avgThroughput) + "</td></tr>\n");
            writer.write("<tr class='metric'><td><strong>Items per Minute</strong></td><td>" + String.format("%.0f", avgThroughput * 60) + "</td></tr>\n");
            
            writer.write("</table>\n");
            
            writer.write("<div class='summary'>\n");
            writer.write("<h3><span class='emoji'>🎯</span> Performance Assessment</h3>\n");
            if (avgThroughput > 10000) {
                writer.write("<p style='color: #4CAF50;'><strong>🏆 EXCELLENT:</strong> System demonstrates exceptional performance with >10K items/sec throughput!</p>\n");
            } else if (avgThroughput > 5000) {
                writer.write("<p style='color: #FF9800;'><strong>👍 GOOD:</strong> System shows good performance with >5K items/sec throughput.</p>\n");
            } else {
                writer.write("<p style='color: #f44336;'><strong>⚠️ NEEDS IMPROVEMENT:</strong> System performance could be optimized.</p>\n");
            }
            writer.write("</div>\n");
            
            writer.write("</div>\n");
            writer.write("</body>\n</html>");
        }
    }
    
    private void generateCsvReport() throws IOException {
        String fileName = String.format("performance_data_%s.csv", timestamp);
        File csvFile = new File(REPORTS_DIR, fileName);
        
        try (FileWriter writer = new FileWriter(csvFile)) {
            writer.write("Test Name,Status,Duration (ms),Processed Items,Avg Throughput (items/sec),Timestamp,Details\n");
            
            for (TestResult result : results) {
                writer.write(String.format("%s,%s,%d,%d,%.2f,%s,\"%s\"\n",
                    result.testName,
                    result.success ? "SUCCESS" : "FAILED",
                    result.durationMs,
                    result.totalProcessed,
                    result.avgThroughput,
                    result.timestamp,
                    result.details != null ? result.details.replace("\"", "'") : ""
                ));
            }
        }
    }
    
    private void generateTextSummary() throws IOException {
        String fileName = String.format("performance_summary_%s.txt", timestamp);
        File txtFile = new File(REPORTS_DIR, fileName);
        
        try (FileWriter writer = new FileWriter(txtFile)) {
            writer.write("=================================================================\n");
            writer.write("                PERFORMANCE TEST SUMMARY REPORT\n");
            writer.write("=================================================================\n");
            writer.write("Report ID: " + timestamp + "\n");
            writer.write("Generated: " + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")) + "\n");
            writer.write("=================================================================\n\n");
            
            writer.write("TEST RESULTS:\n");
            writer.write("-----------------------------------------------------------------\n");
            for (TestResult result : results) {
                writer.write(String.format("✓ %s: %s\n", result.testName, result.success ? "SUCCESS" : "FAILED"));
                writer.write(String.format("  Duration: %,d ms\n", result.durationMs));
                writer.write(String.format("  Processed: %,d items\n", result.totalProcessed));
                writer.write(String.format("  Throughput: %.2f items/sec\n", result.avgThroughput));
                if (result.details != null) {
                    writer.write(String.format("  Details: %s\n", result.details));
                }
                writer.write("\n");
            }
            
            long totalProcessed = results.stream().mapToLong(r -> r.totalProcessed).sum();
            long totalDuration = results.stream().mapToLong(r -> r.durationMs).sum();
            double avgThroughput = results.stream().mapToDouble(r -> r.avgThroughput).average().orElse(0);
            long successCount = results.stream().mapToLong(r -> r.success ? 1 : 0).sum();
            
            writer.write("OVERALL METRICS:\n");
            writer.write("-----------------------------------------------------------------\n");
            writer.write(String.format("Total Tests: %d\n", results.size()));
            writer.write(String.format("Success Rate: %.1f%% (%d/%d)\n", (double)successCount * 100 / results.size(), successCount, results.size()));
            writer.write(String.format("Total Items Processed: %,d\n", totalProcessed));
            writer.write(String.format("Total Duration: %,d ms (%.2f seconds)\n", totalDuration, totalDuration / 1000.0));
            writer.write(String.format("Average Throughput: %.2f items/sec\n", avgThroughput));
            writer.write(String.format("Items per Minute: %.0f\n", avgThroughput * 60));
            writer.write("=================================================================\n");
        }
    }
    
    private void createReportsDirectory() {
        File dir = new File(REPORTS_DIR);
        if (!dir.exists()) {
            dir.mkdirs();
        }
    }
    
    private static class TestResult {
        String testName;
        boolean success;
        long durationMs;
        long totalProcessed;
        double avgThroughput;
        String details;
        String timestamp;
    }
}