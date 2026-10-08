package com.founder.debateservice.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties(prefix = "redis")
public class RedisProperties {

    private long debateTtlSeconds = 7200;
    private long debateDepletionGraceSeconds = 300;
    private long participantGraceSeconds = 180;
}
