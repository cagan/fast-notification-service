package com.fastnotification.controller;

import com.fastnotification.service.MetricsService;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Meter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.lang.management.ThreadMXBean;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/metrics")
@RequiredArgsConstructor
@Slf4j
public class MetricsController {
    
    private final MetricsService metricsService;
    private final MeterRegistry meterRegistry;
    
    @GetMapping("/performance")
    public ResponseEntity<Map<String, Object>> getPerformanceMetrics() {
        Map<String, Object> metrics = new HashMap<>();
        
        // JVM Metrics
        MemoryMXBean memoryBean = ManagementFactory.getMemoryMXBean();
        ThreadMXBean threadBean = ManagementFactory.getThreadMXBean();
        
        Map<String, Object> jvmMetrics = new HashMap<>();
        jvmMetrics.put("memory_used_mb", memoryBean.getHeapMemoryUsage().getUsed() / 1024 / 1024);
        jvmMetrics.put("memory_max_mb", memoryBean.getHeapMemoryUsage().getMax() / 1024 / 1024);
        jvmMetrics.put("memory_utilization_percent", 
            (double) memoryBean.getHeapMemoryUsage().getUsed() / memoryBean.getHeapMemoryUsage().getMax() * 100);
        jvmMetrics.put("threads_live", threadBean.getThreadCount());
        jvmMetrics.put("threads_daemon", threadBean.getDaemonThreadCount());
        
        metrics.put("jvm", jvmMetrics);
        
        // Application Metrics
        Map<String, Object> appMetrics = new HashMap<>();
        
        // Get all meters and their values
        meterRegistry.getMeters().forEach(meter -> {
            String name = meter.getId().getName();
            if (name.startsWith("notification.") || name.startsWith("database.") || name.startsWith("threadpool.")) {
                meter.measure().forEach(measurement -> {
                    String key = name + "." + measurement.getStatistic().name().toLowerCase();
                    appMetrics.put(key, measurement.getValue());
                });
            }
        });
        
        metrics.put("application", appMetrics);
        
        return ResponseEntity.ok(metrics);
    }
    
    @GetMapping("/analysis")
    public ResponseEntity<String> performAnalysis() {
        metricsService.analyzePerformance();
        return ResponseEntity.ok("Performance analysis completed. Check logs for details.");
    }
    
    @GetMapping("/health")
    public ResponseEntity<Map<String, Object>> getSystemHealth() {
        Map<String, Object> health = new HashMap<>();
        
        // Memory health
        MemoryMXBean memoryBean = ManagementFactory.getMemoryMXBean();
        double memoryUtilization = (double) memoryBean.getHeapMemoryUsage().getUsed() / 
                                  memoryBean.getHeapMemoryUsage().getMax() * 100;
        
        health.put("memory_status", memoryUtilization < 80 ? "HEALTHY" : "WARNING");
        health.put("memory_utilization", memoryUtilization);
        
        // Thread health
        ThreadMXBean threadBean = ManagementFactory.getThreadMXBean();
        health.put("thread_count", threadBean.getThreadCount());
        health.put("thread_status", threadBean.getThreadCount() < 200 ? "HEALTHY" : "WARNING");
        
        // Overall status
        boolean isHealthy = memoryUtilization < 80 && threadBean.getThreadCount() < 200;
        health.put("overall_status", isHealthy ? "HEALTHY" : "WARNING");
        
        return ResponseEntity.ok(health);
    }
    
    @GetMapping("/counters")
    public ResponseEntity<Map<String, Double>> getCounters() {
        Map<String, Double> counters = meterRegistry.getMeters().stream()
            .filter(meter -> meter instanceof io.micrometer.core.instrument.Counter)
            .collect(Collectors.toMap(
                meter -> meter.getId().getName(),
                meter -> ((io.micrometer.core.instrument.Counter) meter).count()
            ));
        
        return ResponseEntity.ok(counters);
    }
    
    @GetMapping("/gauges")
    public ResponseEntity<Map<String, Double>> getGauges() {
        Map<String, Double> gauges = meterRegistry.getMeters().stream()
            .filter(meter -> meter instanceof io.micrometer.core.instrument.Gauge)
            .collect(Collectors.toMap(
                meter -> meter.getId().getName(),
                meter -> ((io.micrometer.core.instrument.Gauge) meter).value()
            ));
        
        return ResponseEntity.ok(gauges);
    }
    
    @GetMapping("/timers")
    public ResponseEntity<Map<String, Object>> getTimers() {
        Map<String, Object> timers = new HashMap<>();
        
        meterRegistry.getMeters().stream()
            .filter(meter -> meter instanceof io.micrometer.core.instrument.Timer)
            .forEach(meter -> {
                io.micrometer.core.instrument.Timer timer = (io.micrometer.core.instrument.Timer) meter;
                Map<String, Object> timerData = new HashMap<>();
                timerData.put("count", timer.count());
                timerData.put("mean_ms", timer.mean(java.util.concurrent.TimeUnit.MILLISECONDS));
                timerData.put("max_ms", timer.max(java.util.concurrent.TimeUnit.MILLISECONDS));
                timerData.put("total_time_ms", timer.totalTime(java.util.concurrent.TimeUnit.MILLISECONDS));
                
                timers.put(meter.getId().getName(), timerData);
            });
        
        return ResponseEntity.ok(timers);
    }
    
    @PostMapping("/load-test")
    public ResponseEntity<String> startLoadTest(@RequestParam(defaultValue = "100") int noteCount,
                                               @RequestParam(defaultValue = "10") int concurrency) {
        log.info("Starting load test with {} notes and {} concurrency", noteCount, concurrency);
        
        // This would trigger a load test - implementation depends on your testing framework
        // For now, just return a message
        return ResponseEntity.ok(String.format("Load test started: %d notes, %d concurrency", noteCount, concurrency));
    }
    
    @GetMapping("/summary")
    public ResponseEntity<Map<String, Object>> getMetricsSummary() {
        Map<String, Object> summary = new HashMap<>();
        
        // Key performance indicators
        summary.put("timestamp", System.currentTimeMillis());
        
        // Get notification metrics
        Map<String, Object> notifications = new HashMap<>();
        meterRegistry.getMeters().stream()
            .filter(meter -> meter.getId().getName().startsWith("notification."))
            .forEach(meter -> {
                if (meter instanceof io.micrometer.core.instrument.Counter) {
                    notifications.put(meter.getId().getName(), ((io.micrometer.core.instrument.Counter) meter).count());
                } else if (meter instanceof io.micrometer.core.instrument.Gauge) {
                    notifications.put(meter.getId().getName(), ((io.micrometer.core.instrument.Gauge) meter).value());
                }
            });
        summary.put("notifications", notifications);
        
        // Get database metrics
        Map<String, Object> database = new HashMap<>();
        meterRegistry.getMeters().stream()
            .filter(meter -> meter.getId().getName().startsWith("database."))
            .forEach(meter -> {
                if (meter instanceof io.micrometer.core.instrument.Counter) {
                    database.put(meter.getId().getName(), ((io.micrometer.core.instrument.Counter) meter).count());
                } else if (meter instanceof io.micrometer.core.instrument.Timer) {
                    io.micrometer.core.instrument.Timer timer = (io.micrometer.core.instrument.Timer) meter;
                    database.put(meter.getId().getName() + "_mean_ms", timer.mean(java.util.concurrent.TimeUnit.MILLISECONDS));
                }
            });
        summary.put("database", database);
        
        // Get thread pool metrics
        Map<String, Object> threadPool = new HashMap<>();
        meterRegistry.getMeters().stream()
            .filter(meter -> meter.getId().getName().startsWith("threadpool."))
            .forEach(meter -> {
                if (meter instanceof io.micrometer.core.instrument.Gauge) {
                    threadPool.put(meter.getId().getName(), ((io.micrometer.core.instrument.Gauge) meter).value());
                }
            });
        summary.put("threadpool", threadPool);
        
        return ResponseEntity.ok(summary);
    }
}
