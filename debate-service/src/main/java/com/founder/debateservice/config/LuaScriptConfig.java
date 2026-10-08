package com.founder.debateservice.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.scripting.support.ResourceScriptSource;

@Configuration
public class LuaScriptConfig {

    @Bean
    public RedisScript<Long> addReactionScript() {
        var script = new DefaultRedisScript<Long>();
        script.setScriptSource(new ResourceScriptSource(
                new ClassPathResource("scripts/add_reaction.lua")));
        script.setResultType(Long.class);
        return script;
    }

    @Bean
    public RedisScript<Long> updateReactionScript() {
        var script = new DefaultRedisScript<Long>();
        script.setScriptSource(new ResourceScriptSource(
                new ClassPathResource("scripts/update_reaction.lua")));
        script.setResultType(Long.class);
        return script;
    }

    @Bean
    public RedisScript<Long> deleteReactionScript() {
        var script = new DefaultRedisScript<Long>();
        script.setScriptSource(new ResourceScriptSource(
                new ClassPathResource("scripts/delete_reaction.lua")));
        script.setResultType(Long.class);
        return script;
    }

    @Bean
    public RedisScript<Long> voteDeltaScript() {
        var script = new DefaultRedisScript<Long>();
        script.setScriptSource(new ResourceScriptSource(
                new ClassPathResource("scripts/vote_delta.lua")));
        script.setResultType(Long.class);
        return script;
    }

    @Bean
    public RedisScript<Long> mvpVoteDeltaScript() {
        var script = new DefaultRedisScript<Long>();
        script.setScriptSource(new ResourceScriptSource(
                new ClassPathResource("scripts/mvp_vote_delta.lua")));
        script.setResultType(Long.class);
        return script;
    }
}
