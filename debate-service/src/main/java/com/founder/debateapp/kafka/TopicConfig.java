package com.founder.debateapp.kafka;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class TopicConfig {

    @Bean
    public NewTopic debateEvents() {
        return TopicBuilder.name("debate.events")
                .partitions(3)
                .replicas(1)
                .build();
    }
}
