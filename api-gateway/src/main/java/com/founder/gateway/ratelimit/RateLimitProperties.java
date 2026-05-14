package com.founder.gateway.ratelimit;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.Map;

@Data
@Component
@ConfigurationProperties(prefix = "gateway.rate-limit")
public class RateLimitProperties {

    private boolean enabled = true;
    private String keyPrefix = "ratelimit:";
    private Map<String, RouteLimit> routes;

    @Data
    public static class RouteLimit {
        private String pathPattern;
        private int capacity;
        private int refillSeconds;
        private KeyStrategy keyStrategy = KeyStrategy.USER;
    }

    public enum KeyStrategy {
        IP, USER
    }
}
