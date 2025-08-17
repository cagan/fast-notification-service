package com.fastnotification;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class FastNotificationApplication {
    public static void main(String[] args) {
        SpringApplication.run(FastNotificationApplication.class, args);
    }
}
