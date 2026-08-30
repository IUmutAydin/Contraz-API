package com.founder.notificationservice.config;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.founder.notificationservice.entity.notification.Notification;
import com.founder.notificationservice.entity.notification.NotificationCategory;
import com.founder.notificationservice.entity.notification.NotificationType;
import com.founder.notificationservice.repository.notification.NotificationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.UUID;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestKafkaConfig.class)
@TestPropertySource(properties = {
        "spring.config.import=optional:configserver:",
        "spring.kafka.listener.auto-startup=false",
        "spring.kafka.admin.auto-create=false"
})
public abstract class BaseIT {

    static {
        PostgresTestContainer.getInstance();
    }

    @Autowired
    protected MockMvc mockMvc;
    @Autowired
    protected ObjectMapper objectMapper;
    @Autowired
    protected JdbcTemplate jdbcTemplate;
    @Autowired
    protected NotificationRepository notificationRepository;

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", PostgresTestContainer::getJdbcUrl);
        registry.add("spring.datasource.username", PostgresTestContainer::getUsername);
        registry.add("spring.datasource.password", PostgresTestContainer::getPassword);
    }

    @BeforeEach
    void cleanDatabase() {
        jdbcTemplate.execute("TRUNCATE TABLE notifications, outbox_events RESTART IDENTITY CASCADE");
    }

    protected Notification saveNotification(Integer recipientUserId,
                                            NotificationCategory category,
                                            NotificationType notificationType,
                                            Instant createdAt,
                                            Instant readAt) {
        return saveNotification(recipientUserId, category, notificationType, createdAt, readAt, UUID.randomUUID());
    }

    protected Notification saveNotification(Integer recipientUserId,
                                            NotificationCategory category,
                                            NotificationType notificationType,
                                            Instant createdAt,
                                            Instant readAt,
                                            UUID sourceEventId) {
        JsonNode payload = objectMapper.createObjectNode()
                .put("debateId", 42)
                .put("debateTitle", "Test Debate");
        var notification = Notification.builder()
                .recipientUserId(recipientUserId)
                .category(category)
                .notificationType(notificationType)
                .sourceEventId(sourceEventId)
                .actorUserId(7)
                .payload(payload)
                .readAt(readAt)
                .build();
        notification.setCreatedAt(createdAt);
        return notificationRepository.save(notification);
    }

    protected org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder authenticated(
            org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request,
            Integer userId) {
        return request
                .header("X-Gateway-Secret", "test-gateway-secret")
                .header("X-User-Id", userId.toString())
                .header("X-User-Email", userId + "@example.com")
                .header("X-User-Roles", "USER");
    }
}
