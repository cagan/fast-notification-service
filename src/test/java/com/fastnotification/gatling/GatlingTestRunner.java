package com.fastnotification.gatling;

import io.gatling.app.Gatling;
import io.gatling.core.config.GatlingPropertiesBuilder;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT)
@ActiveProfiles("gatling-test")
@Slf4j
public class GatlingTestRunner {

    public static void main(String[] args) {
        log.info("Starting Gatling Performance Test Runner");
        
        GatlingPropertiesBuilder props = new GatlingPropertiesBuilder()
                .resourcesDirectory("src/test/resources")
                .resultsDirectory("target/gatling")
                .binariesDirectory("target/test-classes")
                .simulationClass("com.fastnotification.gatling.NotificationBatchSimulation");
        
        try {
            Gatling.fromMap(props.build());
            log.info("Gatling test completed successfully");
        } catch (Exception e) {
            log.error("Gatling test failed", e);
            System.exit(1);
        }
    }
}