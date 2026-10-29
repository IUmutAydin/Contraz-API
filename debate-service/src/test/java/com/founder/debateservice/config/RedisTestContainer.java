package com.founder.debateservice.config;

import com.redis.testcontainers.RedisContainer;
import org.testcontainers.utility.DockerImageName;

public class RedisTestContainer {

    private static final RedisContainer INSTANCE;

    static {
        INSTANCE = new RedisContainer(DockerImageName.parse("redis:8.10.3")
                .asCompatibleSubstituteFor("redis/redis-stack-server"));
        INSTANCE.start();
    }

    public static RedisContainer getInstance() {
        return INSTANCE;
    }

    public static String getHost() {
        return INSTANCE.getHost();
    }

    public static Integer getPort() {
        return INSTANCE.getFirstMappedPort();
    }

    private RedisTestContainer() {}
}
