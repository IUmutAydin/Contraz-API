package com.founder.debateservice.config;

import org.testcontainers.containers.KafkaContainer;
import org.testcontainers.utility.DockerImageName;

public class KafkaTestContainer {

    private static final KafkaContainer INSTANCE;

    static {
        INSTANCE = new KafkaContainer(
                DockerImageName.parse("confluentinc/cp-kafka:7.6.1")
        );
        INSTANCE.start();
    }

    public static KafkaContainer getInstance() {
        return INSTANCE;
    }

    public static String getBootstrapServers() {
        return INSTANCE.getBootstrapServers();
    }

    private KafkaTestContainer() {}
}
