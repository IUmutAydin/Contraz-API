package com.founder.debateservice.config;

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
    public NewTopic debateEvents() {
        return TopicBuilder.name("debate.events")
                .partitions(3)
                .replicas(replicationFactor)
                .build();
    }

    @Bean
    public NewTopic debateEventsDlt() {
        return TopicBuilder.name("debate.events.DLT")
                .partitions(3)
                .replicas(replicationFactor)
                .build();
    }

    @Bean
    public NewTopic moderationReportEvents() {
        return TopicBuilder.name("moderation.events")
                .partitions(3)
                .replicas(replicationFactor)
                .build();
    }

    @Bean
    public NewTopic moderationDebateEvents() {
        return TopicBuilder.name("moderation.debate.events")
                .partitions(3)
                .replicas(replicationFactor)
                .build();
    }

    @Bean
    public NewTopic moderationDebateEventsDlt() {
        return TopicBuilder.name("moderation.debate.events.DLT")
                .partitions(3)
                .replicas(replicationFactor)
                .build();
    }
}
