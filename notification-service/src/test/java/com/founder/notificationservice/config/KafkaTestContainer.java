package com.founder.notificationservice.config;

import org.testcontainers.containers.KafkaContainer;
import org.testcontainers.utility.DockerImageName;

public final class KafkaTestContainer {

    private static final KafkaContainer INSTANCE;

    static {
        INSTANCE = new KafkaContainer(DockerImageName.parse("confluentinc/cp-kafka:7.6.1"));
        INSTANCE.start();
    }

    private KafkaTestContainer() {
    }

    public static KafkaContainer getInstance() {
        return INSTANCE;
    }

    public static String getBootstrapServers() {
        return INSTANCE.getBootstrapServers();
    }
}
