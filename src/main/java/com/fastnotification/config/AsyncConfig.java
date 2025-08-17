package com.fastnotification.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;

@Configuration
@EnableAsync
@Slf4j
public class AsyncConfig {
    
    @Value("${notification.thread.pool.core-size:10}")
    private int corePoolSize;
    
    @Value("${notification.thread.pool.max-size:50}")
    private int maxPoolSize;
    
    @Value("${notification.thread.pool.queue-capacity:100}")
    private int queueCapacity;
    
    @Value("${notification.thread.pool.keep-alive:60}")
    private int keepAliveSeconds;
    
    @Bean(name = "notificationTaskExecutor")
    public ThreadPoolTaskExecutor notificationTaskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        
        executor.setCorePoolSize(corePoolSize);
        executor.setMaxPoolSize(maxPoolSize);
        executor.setQueueCapacity(queueCapacity);
        executor.setKeepAliveSeconds(keepAliveSeconds);
        executor.setThreadNamePrefix("NotificationAsync-");
        
        executor.setRejectedExecutionHandler((runnable, executor1) -> {
            log.warn("Notification task rejected. Queue is full. Task: {}", runnable.toString());
        });
        
        executor.initialize();
        
        log.info("Notification thread pool configured: core={}, max={}, queue={}, keepAlive={}s", 
                corePoolSize, maxPoolSize, queueCapacity, keepAliveSeconds);
        
        return executor;
    }
}