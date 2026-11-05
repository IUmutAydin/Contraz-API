package com.founder.debateservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.data.mongodb.config.EnableMongoAuditing;
import org.springframework.scheduling.annotation.EnableScheduling;

import com.founder.debateservice.config.RedisProperties;
import com.founder.debateservice.properties.ReactionProperties;
import com.redis.om.spring.annotations.EnableRedisDocumentRepositories;

@SpringBootApplication
@EnableJpaAuditing
@EnableMongoAuditing
@EnableScheduling
@EnableDiscoveryClient
@EnableConfigurationProperties({RedisProperties.class, ReactionProperties.class})
@EnableRedisDocumentRepositories(basePackages = "com.founder.debateservice.*")
public class DebateServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(DebateServiceApplication.class, args);
    }
}
