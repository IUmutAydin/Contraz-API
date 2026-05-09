package com.founder.debateapp.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Getter
@Setter
@Configuration
@ConfigurationProperties(prefix = "redis")
public class RedisProperties {

    private Presence presence = new Presence();
    private Cache cache = new Cache();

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
        private long profileTtlSeconds = 43200;
    }
}
