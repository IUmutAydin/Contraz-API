package com.founder.fileservice.config;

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
    public NewTopic profilePictureEvents() {
        return TopicBuilder.name("profile-picture.events")
                .partitions(3)
                .replicas(replicationFactor)
                .build();
    }

    @Bean
    public NewTopic profilePictureEventsDlt() {
        return TopicBuilder.name("profile-picture.events.DLT")
                .partitions(3)
                .replicas(replicationFactor)
                .build();
    }

    @Bean
    public NewTopic clubBannerEvents() {
        return TopicBuilder.name("club-banner.events")
                .partitions(3)
                .replicas(replicationFactor)
                .build();
    }

    @Bean
    public NewTopic clubBannerEventsDlt() {
        return TopicBuilder.name("club-banner.events.DLT")
                .partitions(3)
                .replicas(replicationFactor)
                .build();
    }

    @Bean
    public NewTopic moderationFileEvents() {
        return TopicBuilder.name("moderation.file.events")
                .partitions(3)
                .replicas(replicationFactor)
                .build();
    }

    @Bean
    public NewTopic moderationFileEventsDlt() {
        return TopicBuilder.name("moderation.file.events.DLT")
                .partitions(3)
                .replicas(replicationFactor)
                .build();
    }
}
