package com.fastnotification.config;

import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import org.apache.kafka.clients.admin.AdminClientConfig;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.*;
import org.springframework.kafka.listener.ContainerProperties;
import org.springframework.kafka.support.micrometer.KafkaRecordSenderContext;
import org.springframework.kafka.support.micrometer.KafkaTemplateObservationConvention;

import java.util.HashMap;
import java.util.Map;

@Configuration
@RequiredArgsConstructor
public class KafkaConfig {

    private final MeterRegistry meterRegistry;

    @Value("${spring.kafka.bootstrap-servers:localhost:9092}")
    private String bootstrapServers;

    @Value("${notification.kafka.topic:notification-events}")
    private String notificationTopic;

    @Value("${notification.kafka.dlq.topic:notification-events-dlq}")
    private String dlqTopic;

    @Value("${alert.kafka.topic:alert-events}")
    private String alertTopic;

    @Value("${notification.delivery.topic:notification-delivery-events}")
    private String deliveryTopic;

    @Value("${notification.kafka.consumer.group-id:notification-consumer-group}")
    private String consumerGroupId;

    @Value("${notification.kafka.consumer.dlq-group-id:notification-dlq-consumer-group}")
    private String dlqConsumerGroupId;

    // Producer Configuration
    @Bean
    public ProducerFactory<String, String> producerFactory() {
        Map<String, Object> configProps = new HashMap<>();
        configProps.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        configProps.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        configProps.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        
        // Performance optimizations
        configProps.put(ProducerConfig.BATCH_SIZE_CONFIG, 32768); // 32KB batch size
        configProps.put(ProducerConfig.LINGER_MS_CONFIG, 5); // Wait 5ms for batching
        configProps.put(ProducerConfig.COMPRESSION_TYPE_CONFIG, "snappy"); // Enable compression
        configProps.put(ProducerConfig.BUFFER_MEMORY_CONFIG, 67108864); // 64MB buffer
        
        // Reliability settings
        configProps.put(ProducerConfig.ACKS_CONFIG, "all"); // Wait for all replicas
        configProps.put(ProducerConfig.RETRIES_CONFIG, 3);
        configProps.put(ProducerConfig.RETRY_BACKOFF_MS_CONFIG, 1000);
        configProps.put(ProducerConfig.REQUEST_TIMEOUT_MS_CONFIG, 30000);
        configProps.put(ProducerConfig.DELIVERY_TIMEOUT_MS_CONFIG, 120000);
        
        // Idempotence
        configProps.put(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, true);
        configProps.put(ProducerConfig.MAX_IN_FLIGHT_REQUESTS_PER_CONNECTION, 1);

        return new DefaultKafkaProducerFactory<>(configProps);
    }

    @Bean
    public KafkaTemplate<String, String> kafkaTemplate() {
        KafkaTemplate<String, String> template = new KafkaTemplate<>(producerFactory());
        
        // Enable observability
        template.setObservationEnabled(true);
        template.setObservationConvention(new KafkaTemplateObservationConvention() {
            @Override
            public String getName() {
                return "kafka.producer";
            }
        });
        
        return template;
    }

    // Consumer Configuration
    @Bean
    public ConsumerFactory<String, String> consumerFactory() {
        Map<String, Object> configProps = new HashMap<>();
        configProps.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        configProps.put(ConsumerConfig.GROUP_ID_CONFIG, consumerGroupId);
        configProps.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        configProps.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        
        // Performance optimizations
        configProps.put(ConsumerConfig.FETCH_MIN_BYTES_CONFIG, 1024); // 1KB minimum fetch
        configProps.put(ConsumerConfig.FETCH_MAX_WAIT_MS_CONFIG, 500); // Wait max 500ms
        configProps.put(ConsumerConfig.MAX_PARTITION_FETCH_BYTES_CONFIG, 1048576); // 1MB max per partition
        configProps.put(ConsumerConfig.MAX_POLL_RECORDS_CONFIG, 100); // Process 100 records at once
        
        // Reliability settings
        configProps.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        configProps.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false); // Manual commit for reliability
        configProps.put(ConsumerConfig.SESSION_TIMEOUT_MS_CONFIG, 30000);
        configProps.put(ConsumerConfig.HEARTBEAT_INTERVAL_MS_CONFIG, 3000);

        return new DefaultKafkaConsumerFactory<>(configProps);
    }

    @Bean
    public ConcurrentKafkaListenerContainerFactory<String, String> batchKafkaListenerFactory() {
        ConcurrentKafkaListenerContainerFactory<String, String> factory = 
            new ConcurrentKafkaListenerContainerFactory<>();
        factory.setConsumerFactory(consumerFactory());
        
        // Enable batch processing
        factory.setBatchListener(true);
        
        // Configure manual acknowledgment
        factory.getContainerProperties().setAckMode(ContainerProperties.AckMode.MANUAL_IMMEDIATE);
        
        // Configure error handling
        factory.setCommonErrorHandler(new org.springframework.kafka.listener.DefaultErrorHandler(
            (record, exception) -> {
                // Send to DLQ on error
                KafkaTemplate<String, String> template = kafkaTemplate();
                template.send(dlqTopic, (String) record.key(), (String) record.value());
            },
            new org.springframework.util.backoff.FixedBackOff(1000L, 3L) // 3 retries with 1s delay
        ));
        
        // Enable observability
        factory.getContainerProperties().setObservationEnabled(true);
        
        return factory;
    }

    @Bean
    public ConcurrentKafkaListenerContainerFactory<String, String> kafkaListenerContainerFactory() {
        ConcurrentKafkaListenerContainerFactory<String, String> factory = 
            new ConcurrentKafkaListenerContainerFactory<>();
        factory.setConsumerFactory(consumerFactory());
        
        // Configure manual acknowledgment
        factory.getContainerProperties().setAckMode(ContainerProperties.AckMode.MANUAL_IMMEDIATE);
        
        // Configure error handling
        factory.setCommonErrorHandler(new org.springframework.kafka.listener.DefaultErrorHandler(
            (record, exception) -> {
                // Send to DLQ on error
                KafkaTemplate<String, String> template = kafkaTemplate();
                template.send(dlqTopic, (String) record.key(), (String) record.value());
            },
            new org.springframework.util.backoff.FixedBackOff(1000L, 3L) // 3 retries with 1s delay
        ));
        
        // Enable observability
        factory.getContainerProperties().setObservationEnabled(true);
        
        return factory;
    }

    // Admin Configuration for Topic Creation
    @Bean
    public KafkaAdmin kafkaAdmin() {
        Map<String, Object> configs = new HashMap<>();
        configs.put(AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        return new KafkaAdmin(configs);
    }

    // Topic Definitions
    @Bean
    public NewTopic notificationEventsTopic() {
        return TopicBuilder.name(notificationTopic)
                .partitions(12) // 12 partitions for better parallelism
                .replicas(1) // 1 replica for local development
                .config("retention.ms", "604800000") // 7 days retention
                .config("compression.type", "snappy") // Enable compression
                .config("min.insync.replicas", "1") // Minimum 1 replica for local development
                .build();
    }

    @Bean
    public NewTopic notificationEventsDLQTopic() {
        return TopicBuilder.name(dlqTopic)
                .partitions(3) // Fewer partitions for DLQ
                .replicas(1) // 1 replica for local development
                .config("retention.ms", "2592000000") // 30 days retention for DLQ
                .config("compression.type", "snappy")
                .build();
    }

    @Bean
    public NewTopic alertEventsTopic() {
        return TopicBuilder.name(alertTopic)
                .partitions(6) // 6 partitions for alert events
                .replicas(1) // 1 replica for local development
                .config("retention.ms", "2592000000") // 30 days retention for alerts
                .config("compression.type", "snappy")
                .config("min.insync.replicas", "1") // Minimum 1 replica for local development
                .build();
    }

    @Bean
    public NewTopic notificationDeliveryEventsTopic() {
        return TopicBuilder.name(deliveryTopic)
                .partitions(8) // 8 partitions for delivery events
                .replicas(1) // 1 replica for local development
                .config("retention.ms", "604800000") // 7 days retention for delivery events
                .config("compression.type", "snappy")
                .config("min.insync.replicas", "1") // Minimum 1 replica for local development
                .build();
    }
}