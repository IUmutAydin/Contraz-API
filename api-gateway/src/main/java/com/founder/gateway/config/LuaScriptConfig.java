package com.founder.gateway.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.scripting.support.ResourceScriptSource;

@Configuration
public class LuaScriptConfig {

    @Bean
    public RedisScript<Long> rateLimitScript() {
        var script = new DefaultRedisScript<Long>();
        script.setScriptSource(new ResourceScriptSource(
                new ClassPathResource("scripts/rate_limit.lua")));
        script.setResultType(Long.class);
        return script;
    }
}
