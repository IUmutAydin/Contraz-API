package com.founder.userservice.config;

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
    public NewTopic userEvents() {
        return TopicBuilder.name("user.events")
                .partitions(3)
                .replicas(replicationFactor)
                .build();
    }

    @Bean
    public NewTopic userEventsDlt() {
        return TopicBuilder.name("user.events.DLT")
                .partitions(3)
                .replicas(replicationFactor)
                .build();
    }

    @Bean
    public NewTopic socialEvents() {
        return TopicBuilder.name("social.events")
                .partitions(3)
                .replicas(replicationFactor)
                .build();
    }

    @Bean
    public NewTopic socialEventsDlt() {
        return TopicBuilder.name("social.events.DLT")
                .partitions(3)
                .replicas(replicationFactor)
                .build();
    }

    @Bean
    public NewTopic clubEvents() {
        return TopicBuilder.name("club.events")
                .partitions(3)
                .replicas(replicationFactor)
                .build();
    }

    @Bean
    public NewTopic clubEventsDlt() {
        return TopicBuilder.name("club.events.DLT")
                .partitions(3)
                .replicas(replicationFactor)
                .build();
    }
}
