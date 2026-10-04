package com.founder.fileservice.config;

import org.testcontainers.containers.GenericContainer;
import org.testcontainers.utility.DockerImageName;

public class MinioTestContainer {

    private static final GenericContainer<?> INSTANCE;
    private static final int MINIO_PORT = 9000;

    static {
        INSTANCE = new GenericContainer<>(DockerImageName.parse("ghcr.io/coollabsio/minio:RELEASE.2025-10-15T17-29-55Z"))
                .withCommand("server", "/data")
                .withEnv("MINIO_ROOT_USER", "minioadmin")
                .withEnv("MINIO_ROOT_PASSWORD", "minioadmin123")
                .withExposedPorts(MINIO_PORT);
        INSTANCE.start();
    }

    public static GenericContainer<?> getInstance() { return INSTANCE; }
    public static String getEndpoint() {
        return "http://" + INSTANCE.getHost() + ":" + INSTANCE.getMappedPort(MINIO_PORT);
    }
    public static String getAccessKey() { return "minioadmin"; }
    public static String getSecretKey() { return "minioadmin123"; }

    private MinioTestContainer() {}
}
