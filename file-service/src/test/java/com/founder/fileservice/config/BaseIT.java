package com.founder.fileservice.config;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import software.amazon.awssdk.services.s3.S3Client;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({TestKafkaConfig.class})
@TestPropertySource(properties = {
        "spring.config.import=optional:configserver:",
        "spring.kafka.listener.auto-startup=false",
        "spring.kafka.admin.auto-create=false"
})
public abstract class BaseIT {

    static {
        PostgresTestContainer.getInstance();
        MinioTestContainer.getInstance();
    }

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected ObjectMapper objectMapper;

    @Autowired
    protected JdbcTemplate jdbcTemplate;

    @Autowired
    protected S3Client s3Client;

    protected static final String GATEWAY_SECRET = "test-gateway-secret";

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", PostgresTestContainer::getJdbcUrl);
        registry.add("spring.datasource.username", PostgresTestContainer::getUsername);
        registry.add("spring.datasource.password", PostgresTestContainer::getPassword);
        registry.add("file.storage.endpoint", MinioTestContainer::getEndpoint);
        registry.add("file.storage.access-key", MinioTestContainer::getAccessKey);
        registry.add("file.storage.secret-key", MinioTestContainer::getSecretKey);
        registry.add("file.storage.profiles-public-url", () -> MinioTestContainer.getEndpoint() + "/debate-app-profiles");
    }

    @BeforeEach
    void cleanDatabase() {
        jdbcTemplate.execute("TRUNCATE TABLE club_membership_access, club_banner_metadata, profile_picture_metadata, outbox_events RESTART IDENTITY CASCADE");
        s3Client.listObjectsV2(request -> request.bucket("debate-app-profiles"))
                .contents()
                .forEach(object -> s3Client.deleteObject(request -> request
                        .bucket("debate-app-profiles")
                        .key(object.key())));
    }

    protected String toJson(Object obj) throws JsonProcessingException {
        return objectMapper.writeValueAsString(obj);
    }
}
