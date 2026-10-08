package com.founder.debateservice.config;

import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.utility.DockerImageName;

public class MongoTestContainer {

    private static final MongoDBContainer INSTANCE;

    static {
        INSTANCE = new MongoDBContainer(DockerImageName.parse("mongo:7.0"));
        INSTANCE.start();
    }

    public static MongoDBContainer getInstance() {
        return INSTANCE;
    }

    public static String getConnectionString() {
        return INSTANCE.getConnectionString();
    }

    public static String getHost() {
        return INSTANCE.getHost();
    }

    public static Integer getPort() {
        return INSTANCE.getFirstMappedPort();
    }

    private MongoTestContainer() {}
}
