package com.founder.gateway.config;

import org.testcontainers.containers.GenericContainer;

public class RedisTestContainer {

    private static final GenericContainer<?> INSTANCE;

    static {
        INSTANCE = new GenericContainer<>("redis:7-alpine")
                .withExposedPorts(6379);
        INSTANCE.start();
    }

    public static GenericContainer<?> getInstance() {
        return INSTANCE;
    }

    public static String getHost() {
        return INSTANCE.getHost();
    }

    public static int getPort() {
        return INSTANCE.getMappedPort(6379);
    }

    private RedisTestContainer() {
    }
}
