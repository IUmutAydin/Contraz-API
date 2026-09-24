package com.founder.notificationservice.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class TopicConfig {

    @Value("${kafka.topic.replication-factor:1}")
    private short replicationFactor;

    @Bean
    public NewTopic notificationEvents() {
        return TopicBuilder.name("notification.events")
                .partitions(3)
                .replicas(replicationFactor)
                .build();
    }

    @Bean
    public NewTopic notificationEventsDlt() {
        return TopicBuilder.name("notification.events.DLT")
                .partitions(3)
                .replicas(replicationFactor)
                .build();
    }

}
