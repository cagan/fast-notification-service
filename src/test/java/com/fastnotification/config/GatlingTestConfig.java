package com.fastnotification.config;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.SimpleMongoClientDatabaseFactory;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.utility.DockerImageName;

@TestConfiguration
@Profile("gatling-test")
@Slf4j
public class GatlingTestConfig {

    private static final String MONGO_IMAGE = "mongo:7.0";
    private static final String DATABASE_NAME = "fast_notification_test";
    
    @Bean
    @Primary
    public MongoDBContainer mongoDBContainer() {
        log.info("Starting MongoDB test container for Gatling tests");
        
        MongoDBContainer container = new MongoDBContainer(DockerImageName.parse(MONGO_IMAGE))
                .withExposedPorts(27017)
                .withReuse(true);
        
        container.start();
        
        log.info("MongoDB container started on: {}", container.getReplicaSetUrl());
        return container;
    }
    
    @Bean
    @Primary
    public MongoClient mongoClient(MongoDBContainer mongoDBContainer) {
        String connectionString = mongoDBContainer.getReplicaSetUrl();
        log.info("Creating MongoDB client with connection string: {}", connectionString);
        
        return MongoClients.create(connectionString);
    }
    
    @Bean
    @Primary
    public MongoTemplate mongoTemplate(MongoClient mongoClient) {
        SimpleMongoClientDatabaseFactory factory = new SimpleMongoClientDatabaseFactory(mongoClient, DATABASE_NAME);
        return new MongoTemplate(factory);
    }
}