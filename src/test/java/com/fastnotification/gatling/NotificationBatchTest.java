package com.fastnotification.gatling;

import io.gatling.javaapi.core.*;
import io.gatling.javaapi.http.*;
import static io.gatling.javaapi.core.CoreDsl.*;
import static io.gatling.javaapi.http.HttpDsl.*;

import java.time.Duration;
import java.util.Random;

public class NotificationBatchTest extends Simulation {

    private final Random random = new Random();
    private final String[] userIds = {"user1", "user2", "user3", "user4", "user5"};
    private final String[] titles = {"Meeting", "Appointment", "Reminder", "Task", "Event"};
    private final String[] contents = {
        "Don't forget this important item", 
        "This is a test notification", 
        "Please remember to complete this task"
    };

    private String generateRandomNote() {
        String userId = userIds[random.nextInt(userIds.length)];
        String title = titles[random.nextInt(titles.length)];
        String content = contents[random.nextInt(contents.length)];
        long reminderTime = System.currentTimeMillis() + (random.nextInt(3600) * 1000);
        
        return String.format("""
            {
                "userId": "%s",
                "title": "%s",
                "content": "%s",
                "reminderTime": %d,
                "isActive": true
            }""", userId, title, content, reminderTime);
    }

    HttpProtocolBuilder httpProtocol = http
        .baseUrl("http://localhost:8080")
        .acceptHeader("application/json")
        .contentTypeHeader("application/json")
        .userAgentHeader("Gatling Java Performance Test");

    // Basic Create Note Scenario
    ScenarioBuilder createNoteScenario = scenario("Create Note Load Test")
        .exec(
            http("Create Note")
                .post("/api/notes")
                .body(StringBody(session -> generateRandomNote()))
                .check(status().is(201))
                .check(jsonPath("$.id").saveAs("noteId"))
        );

    // Batch Create Scenario - For millions of operations
    ScenarioBuilder batchCreateScenario = scenario("Batch Create Notes")
        .repeat(1000).on(
            exec(
                http("Batch Create Note")
                    .post("/api/notes")
                    .body(StringBody(session -> generateRandomNote()))
                    .check(status().is(201))
            )
        );

    // Mixed CRUD Operations Scenario
    ScenarioBuilder mixedOperationsScenario = scenario("Mixed CRUD Operations")
        .exec(
            http("Create Note")
                .post("/api/notes")
                .body(StringBody(session -> generateRandomNote()))
                .check(status().is(201))
                .check(jsonPath("$.id").saveAs("noteId"))
        )
        .pause(Duration.ofSeconds(1))
        .exec(
            http("Get Note")
                .get("/api/notes/#{noteId}")
                .check(status().is(200))
        )
        .pause(Duration.ofSeconds(1))
        .exec(
            http("Update Note")
                .put("/api/notes/#{noteId}")
                .body(StringBody(session -> generateRandomNote()))
                .check(status().is(200))
        )
        .pause(Duration.ofSeconds(1))
        .exec(
            http("Delete Note")
                .delete("/api/notes/#{noteId}")
                .check(status().is(204))
        );

    // Read Heavy Scenario
    ScenarioBuilder readHeavyScenario = scenario("Read Heavy Operations")
        .exec(
            http("Get User Notes")
                .get("/api/notes/user/user1")
                .check(status().is(200))
        );

    {
        setUp(
            // Normal Load Test - 1000 concurrent users
            createNoteScenario.injectOpen(
                constantUsersPerSec(100).during(Duration.ofSeconds(10))
            ).protocols(httpProtocol),
            
            // Batch Performance Test - 10,000 concurrent users
            batchCreateScenario.injectOpen(
                rampUsers(10000).during(Duration.ofSeconds(60))
            ).protocols(httpProtocol),
            
            // Mixed Operations - 5000 concurrent users
            mixedOperationsScenario.injectOpen(
                rampUsers(5000).during(Duration.ofSeconds(30))
            ).protocols(httpProtocol),
            
            // Read Heavy Load - 2000 concurrent users
            readHeavyScenario.injectOpen(
                constantUsersPerSec(200).during(Duration.ofSeconds(20))
            ).protocols(httpProtocol)
        ).assertions(
            global().responseTime().max().lt(5000), // Max response time should be less than 5 seconds
            global().responseTime().mean().lt(1000), // Mean response time should be less than 1 second
            global().successfulRequests().percent().gt(95.0) // 95% success rate
        );
    }
}