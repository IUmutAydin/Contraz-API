package com.founder.debateapp.integration.kafka;

import com.founder.debateapp.config.KafkaBaseIT;
import com.founder.debateapp.document.debate.DebateParticipantDocument;
import com.founder.debateapp.document.debate.DebateSessionDocument;
import com.founder.debateapp.document.debate.embed.SessionEmbed;
import com.founder.debateapp.document.debate.embed.UserEmbed;
import com.founder.debateapp.event.*;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static java.util.concurrent.TimeUnit.SECONDS;

class DebateMongoConsumerIT extends KafkaBaseIT {

    private static final String TOPIC = "debate.events";

    private DebateSessionDocument seedSession(Integer debateId, String status) {
        var doc = DebateSessionDocument.builder()
                .debateId(debateId)
                .title("Test Debate")
                .description("desc")
                .status(status)
                .format("ONE_VS_ONE")
                .visibility("PUBLIC")
                .language("en")
                .maxParticipants(2)
                .durationMinutes(60)
                .creator(UserEmbed.builder().userId(1).firstName("John").lastName("Doe").userName("johndoe").build())
                .tags(List.of())
                .deleted(false)
                .build();
        return mongoTemplate.save(doc);
    }

    private void seedParticipantDocument(Integer debateId) {
        var doc = DebateParticipantDocument.builder()
                .session(SessionEmbed.builder().debateId(debateId).build())
                .participants(List.of())
                .build();
        mongoTemplate.save(doc);
    }

    @Test
    void debateCreated_shouldCreateSessionDocument() {
        var event = new DebateCreatedEvent(100, "Test Title", "desc", 1, null, "John", "Doe", "johndoe",
                "DRAFT", "ONE_VS_ONE", "PUBLIC", "en", 2, null, 60, null, List.of());
        kafkaTemplate.send(TOPIC, "100", event);

        await().atMost(30, SECONDS).untilAsserted(() -> {
            var doc = mongoTemplate.findOne(
                    new Query(Criteria.where("debateId").is(100)), DebateSessionDocument.class);
            assertThat(doc).isNotNull();
            assertThat(doc.getTitle()).isEqualTo("Test Title");
            assertThat(doc.getStatus()).isEqualTo("DRAFT");
            assertThat(doc.getCreator().getUserId()).isEqualTo(1);
        });
    }

    @Test
    void debateUpdated_shouldUpdateSessionFields() {
        seedSession(200, "DRAFT");

        var event = new DebateUpdatedEvent(200, "Updated Title", "new desc", 1, Instant.now(), "DRAFT", "TEAM",
                "PUBLIC", "tr", 8, null, 30, null, List.of("tech"), false);
        kafkaTemplate.send(TOPIC, "200", event);

        await().atMost(10, SECONDS).untilAsserted(() -> {
            var doc = mongoTemplate.findOne(
                    new Query(Criteria.where("debateId").is(200)), DebateSessionDocument.class);
            assertThat(doc).isNotNull();
            assertThat(doc.getTitle()).isEqualTo("Updated Title");
            assertThat(doc.getDescription()).isEqualTo("new desc");
            assertThat(doc.getFormat()).isEqualTo("TEAM");
            assertThat(doc.getTags()).containsExactly("tech");
        });
    }

    @Test
    void debateStarted_shouldUpdateStatusAndStartedAt() {
        seedSession(300, "DRAFT");

        var startedAt = Instant.now();
        var event = new DebateStartedEvent(300, "Test Debate", "ONE_VS_ONE", "PUBLIC", List.of(), 1, Instant.now(), "LIVE", startedAt);
        kafkaTemplate.send(TOPIC, "300", event);

        await().atMost(10, SECONDS).untilAsserted(() -> {
            var doc = mongoTemplate.findOne(
                    new Query(Criteria.where("debateId").is(300)), DebateSessionDocument.class);
            assertThat(doc).isNotNull();
            assertThat(doc.getStatus()).isEqualTo("LIVE");
            assertThat(doc.getStartedAt()).isNotNull();
        });
    }

    @Test
    void debateCompleted_shouldUpdateStatusAndEndedAt() {
        seedSession(400, "LIVE");

        var endedAt = Instant.now();
        var event = new DebateCompletedEvent(400, "COMPLETED", endedAt);
        kafkaTemplate.send(TOPIC, "400", event);

        await().atMost(10, SECONDS).untilAsserted(() -> {
            var doc = mongoTemplate.findOne(
                    new Query(Criteria.where("debateId").is(400)), DebateSessionDocument.class);
            assertThat(doc).isNotNull();
            assertThat(doc.getStatus()).isEqualTo("COMPLETED");
            assertThat(doc.getEndedAt()).isNotNull();
        });
    }

    @Test
    void debateCancelled_shouldUpdateStatus() {
        seedSession(500, "LIVE");

        var event = new DebateCancelledEvent(500, "CANCELLED");
        kafkaTemplate.send(TOPIC, "500", event);

        await().atMost(10, SECONDS).untilAsserted(() -> {
            var doc = mongoTemplate.findOne(
                    new Query(Criteria.where("debateId").is(500)), DebateSessionDocument.class);
            assertThat(doc).isNotNull();
            assertThat(doc.getStatus()).isEqualTo("CANCELLED");
        });
    }

    @Test
    void debateDeleted_shouldSetDeletedTrue() {
        seedSession(600, "DRAFT");

        var event = new DebateDeletedEvent(600);
        kafkaTemplate.send(TOPIC, "600", event);

        await().atMost(10, SECONDS).untilAsserted(() -> {
            var doc = mongoTemplate.findOne(
                    new Query(Criteria.where("debateId").is(600)), DebateSessionDocument.class);
            assertThat(doc).isNotNull();
            assertThat(doc.isDeleted()).isTrue();
        });
    }

    @Test
    void participantJoined_shouldAddParticipantToDocument() {
        seedSession(700, "DRAFT");
        seedParticipantDocument(700);

        var event = new ParticipantJoinedEvent(10, 700, 50, "Jane", "Doe", "janedoe",
                "FOR", "PARTICIPANT", "ACCEPTED");
        kafkaTemplate.send(TOPIC, "700", event);

        await().atMost(10, SECONDS).untilAsserted(() -> {
            var doc = mongoTemplate.findOne(
                    new Query(Criteria.where("session.debateId").is(700)), DebateParticipantDocument.class);
            assertThat(doc).isNotNull();
            assertThat(doc.getParticipants()).anySatisfy(p -> {
                assertThat(p.getUser().getUserId()).isEqualTo(50);
                assertThat(p.getSide()).isEqualTo("FOR");
                assertThat(p.getStatus()).isEqualTo("ACCEPTED");
            });
        });
    }

    @Test
    void participantAccepted_shouldUpdateParticipantStatus() {
        seedSession(800, "LIVE");
        seedParticipantDocument(800);

        var joinEvent = new ParticipantJoinedEvent(20, 800, 60, "Bob", "Smith", "bobsmith",
                "AGAINST", "PARTICIPANT", "JOIN_REQUESTED");
        kafkaTemplate.send(TOPIC, "800", joinEvent);

        await().atMost(10, SECONDS).untilAsserted(() -> {
            var doc = mongoTemplate.findOne(
                    new Query(Criteria.where("session.debateId").is(800)), DebateParticipantDocument.class);
            assertThat(doc).isNotNull();
            assertThat(doc.getParticipants()).anySatisfy(p ->
                    assertThat(p.getStatus()).isEqualTo("JOIN_REQUESTED"));
        });

        var acceptEvent = new ParticipantAcceptedEvent(20, 800, 60, "Bob", "Smith", "bobsmith",
                "AGAINST", "PARTICIPANT", "ACCEPTED");
        kafkaTemplate.send(TOPIC, "800", acceptEvent);

        await().atMost(10, SECONDS).untilAsserted(() -> {
            var doc = mongoTemplate.findOne(
                    new Query(Criteria.where("session.debateId").is(800)), DebateParticipantDocument.class);
            assertThat(doc).isNotNull();
            assertThat(doc.getParticipants()).anySatisfy(p -> {
                assertThat(p.getParticipantId()).isEqualTo(20);
                assertThat(p.getStatus()).isEqualTo("ACCEPTED");
            });
        });
    }

    @Test
    void participantModeratorAssigned_shouldUpdateParticipantRole() {
        seedSession(900, "LIVE");
        seedParticipantDocument(900);

        var joinEvent = new ParticipantJoinedEvent(30, 900, 70, "Mod", "User", "moduser",
                "OBSERVER", "PARTICIPANT", "ACCEPTED");
        kafkaTemplate.send(TOPIC, "900", joinEvent);

        await().atMost(10, SECONDS).untilAsserted(() -> {
            var doc = mongoTemplate.findOne(
                    new Query(Criteria.where("session.debateId").is(900)), DebateParticipantDocument.class);
            assertThat(doc).isNotNull();
            assertThat(doc.getParticipants()).isNotEmpty();
        });

        var modEvent = new ParticipantModeratorAssignedEvent(30, 900, 70, "Mod", "User", "moduser", "MODERATOR");
        kafkaTemplate.send(TOPIC, "900", modEvent);

        await().atMost(10, SECONDS).untilAsserted(() -> {
            var doc = mongoTemplate.findOne(
                    new Query(Criteria.where("session.debateId").is(900)), DebateParticipantDocument.class);
            assertThat(doc).isNotNull();
            assertThat(doc.getParticipants()).anySatisfy(p ->
                    assertThat(p.getRole()).isEqualTo("MODERATOR"));
        });
    }
}
