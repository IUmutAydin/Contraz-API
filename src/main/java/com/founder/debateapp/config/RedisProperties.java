package com.founder.debateapp.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.util.Map;

@Getter
@Setter
@Configuration
@ConfigurationProperties(prefix = "application.redis")
public class RedisProperties {

    private Presence presence = new Presence();
    private Cache cache = new Cache();
    private RateLimit rateLimit = new RateLimit();

    @Getter
    @Setter
    public static class Presence {
        private long userTtlSeconds = 60;
        private long heartbeatIntervalSeconds = 30;
    }

    @Getter
    @Setter
    public static class Cache {
        private long debateTtlSeconds = 7200;
        private long profileTtlSeconds = 7200;
    }

    @Getter
    @Setter
    public static class RateLimit {
        private Map<String, Integer> endpoints = Map.of(
                "argument-add", 10,
                "argument-update", 5,
                "reaction-add", 20,
                "chat-send", 30,
                "chat-edit", 10,
                "vote", 5,
                "join-leave", 5,
                "debate-create", 5,
                "global", 200
        );
        private int defaultWindowSeconds = 60;
        private int debateCreateWindowSeconds = 3600;
    }
}
